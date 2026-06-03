import { Hono } from 'hono';
import { serve } from '@hono/node-server';
import { createNodeWebSocket } from '@hono/node-ws';
import type { WSContext } from 'hono/ws';
import type WebSocket from 'ws';
import stream from 'stream';
import * as k8s from '@kubernetes/client-node';
import * as jwt from 'jose';
import { nanoid } from 'nanoid';
import dotenv from 'dotenv';
import { type tokenBody, type TerminalTokenPayload} from './types.ts';

const SERVICE_NAME = "terminal";
dotenv.config();

const kc = new k8s.KubeConfig();
kc.loadFromDefault();
const k8sExec = new k8s.Exec(kc);

const app = new Hono<{
    Variables: TerminalTokenPayload;
}>();

const { injectWebSocket, upgradeWebSocket } = createNodeWebSocket({ app });

app.get("/health", c => {
    return c.json({ status: "ok", service: SERVICE_NAME });
});

class WebSocketWritableStream extends stream.Writable {
    private ws: WSContext;

    constructor(ws: WSContext) {
        super({ highWaterMark: 16 * 1024 }); 
        this.ws = ws;
    }

    _write(
        chunk: Buffer | string, 
        _: BufferEncoding, 
        callback: (error?: Error | null) => void
    ): void {
        if (this.ws.readyState !== 1) { 
            return callback(new Error('WebSocket connection is closed.'));
        }

        try {
            const rawSocket = this.ws.raw as WebSocket;
            
            if (rawSocket && typeof rawSocket.send === 'function') {
                rawSocket.send(chunk, (err?: Error) => {
                    if (err) callback(err);
                    else callback(null);
                });
            } else {
                this.ws.send(chunk.toString());
                callback(null);
            }
        } catch (err) {
            callback(err instanceof Error ? err : new Error(String(err)));
        }
    }
}

interface ExtendedWebSocket extends WebSocket {
    isAlive: boolean;
    lastActivityTime: number;
    userId: string;
}

const INACTIVITY_LIMIT_MS = 10 * 60 * 1000; // 10 Minutes
const PING_INTERVAL_MS = 1 * 60 * 1000; // 1 Minute
const MAX_CONCURRENT_SESSIONS = 2;

const activeSockets = new Set<ExtendedWebSocket>();
const userConnectionCounts = new Map<string, number>();

const DENIED_NAMESPACES = new Set([
    'kube-system',
    'sh8t-el5msa',
    'observability',
    'storage',
    'tigera-operator',
    'nginx-gateway',
    'cert-manager',
    'gateway',
    'calico-apiserver',
    'calico-system',
]);
 
const ALLOWED_ENTRYPOINTS = new Set([
    '/bin/bash',
    '/bin/sh',
    '/bin/ash',
    '/bin/zsh',
    '/usr/bin/bash',
    '/usr/bin/sh',
    '/usr/bin/zsh',
]);

const usedTokens = new Set<string>();
setInterval(() => usedTokens.clear(), 90 * 1000);

const TERMINAL_SECRET = (() => {
    const raw = process.env.TERMINAL_SECRET;
    if (!raw) throw new Error('TERMINAL_SECRET env var is not set');
    return new TextEncoder().encode(raw);
})();

function decrementUserCount(userId: string) {
    const current = userConnectionCounts.get(userId) || 0;
    if (current > 1) {
        userConnectionCounts.set(userId, current - 1);
    } else {
        userConnectionCounts.delete(userId);
    }
}


setInterval(() => {
    const now = Date.now();
    
    activeSockets.forEach((ws) => {
        if (!ws.isAlive) {
            activeSockets.delete(ws);
            decrementUserCount(ws.userId);
            return ws.terminate();
        }

        if (now - ws.lastActivityTime > INACTIVITY_LIMIT_MS) {
            ws.send('\r\n\x1b[31mSession closed due to inactivity.\x1b[0m\r\n');
            activeSockets.delete(ws);
            decrementUserCount(ws.userId);
            return ws.close();
        }

        ws.isAlive = false;
        ws.ping();
    });
}, PING_INTERVAL_MS);

app.post('/token', async c => {
    let body: tokenBody;
    try {
        body = await c.req.json();
    } catch {
        return c.json({ error: 'Invalid JSON body' }, 400);
    }

    const { userId, namespace, entry, podName } = body;

    if (!userId || !podName || !namespace || !entry) {
    return c.json({ error: 'Missing required fields' }, 400);
}
    if (DENIED_NAMESPACES.has(namespace)) {
        return c.json({ error: 'You don\'t have access to this project' }, 403);
    }

    if (!ALLOWED_ENTRYPOINTS.has(entry)) {
        return c.json({ error: 'Invalid entry point' }, 400);
    }

    const token = await new jwt.SignJWT(body)
        .setProtectedHeader({ alg: 'HS256' })
        .setIssuedAt()
        .setExpirationTime('1m')
        .setJti(nanoid())
        .sign(TERMINAL_SECRET);

    return c.json({ token }, 200);
});

app.get('/terminal', async (c, next) => {

    const token = c.req.query('token');
        if (!token) return c.text('401 Unauthorized: Missing token', 401);
 
        let payload: TerminalTokenPayload;
        try {
            const result = await jwt.jwtVerify(token, TERMINAL_SECRET);
            payload = result.payload as TerminalTokenPayload;
        } catch {
            return c.text('401 Unauthorized: Invalid or expired token', 401);
        }
 
        if (!payload.jti || usedTokens.has(payload.jti)) {
            return c.text('401 Unauthorized: Token already used', 401);
        }
        usedTokens.add(payload.jti);
 
    const currentCount = userConnectionCounts.get(payload.userId) || 0;
    if (currentCount >= MAX_CONCURRENT_SESSIONS) {
        return c.text('Too Many Requests: You are only allowd 2 active terminals simultaneously.', 429);
    }

    c.set('userId',    payload.userId);
    c.set('podName',   payload.podName);
    c.set('namespace', payload.namespace);
    c.set('entry',     payload.entry);
    c.set('containerName',     payload.containerName);


    await next();
}, 

upgradeWebSocket(c => {
    const podName = c.get('podName') || "";
    const namespace = c.get('namespace') || 'apps';
    const containerName = c.get('containerName') || "";
    const entry = c.get('entry') || '/bin/bash';
    const userId = c.get('userId') as string;

    const stdin = new stream.PassThrough();

    return {
        onOpen(_event: Event, ws: WSContext) {
            const wsStream = new WebSocketWritableStream(ws);

            const rawSocket = ws.raw as ExtendedWebSocket;
            if (rawSocket && typeof rawSocket.on === 'function') {
                rawSocket.isAlive = true;
                rawSocket.lastActivityTime = Date.now();
                rawSocket.userId = userId;
                activeSockets.add(rawSocket);
                
                const currentCount = userConnectionCounts.get(userId) || 0;
                userConnectionCounts.set(userId, currentCount + 1);
                
                rawSocket.on('pong', () => {
                    rawSocket.isAlive = true;
                });
            }

            const runExec = (resolvedEntry: string) => k8sExec.exec(
                namespace,
                podName,
                containerName,
                [resolvedEntry],
                wsStream, 
                wsStream, 
                stdin,
                true,
                (status: k8s.V1Status) => {
                    ws.send(`\r\nSession closed with status: ${status.status}\r\n`);
                    ws.close();
                }
            );

            runExec(entry).catch(() => {
                const fallback = '/bin/sh';
                if (entry === fallback) {
                    ws.send(`\r\nExecution failed: could not start ${entry}\r\n`);
                    ws.close();
                    return;
                }
                ws.send(`\r\n\x1b[33m${entry} not found, retrying with ${fallback}...\x1b[0m\r\n`);
                runExec(fallback).catch((err: Error) => {
                    ws.send(`\r\nExecution failed: ${err.message}\r\n`);
                    ws.close();
                });
            });
        },
        onMessage(event: MessageEvent, ws: WSContext) {
            const rawSocket = ws.raw as ExtendedWebSocket;
            if (rawSocket) {
                rawSocket.lastActivityTime = Date.now();
            }

            const message = String(event.data);
            stdin.write(message);
        },
        onClose(_event: Event, ws: WSContext) {
            const rawSocket = ws.raw as ExtendedWebSocket;
            if (rawSocket) {
                activeSockets.delete(rawSocket);
                decrementUserCount(rawSocket.userId);
            }
            stdin.end();
        }
    };
}));

const server = serve({ fetch: app.fetch, port: 3002 }, (info) => {
    console.log(`terminal gateway active on port ${info.port}`);
});
injectWebSocket(server);