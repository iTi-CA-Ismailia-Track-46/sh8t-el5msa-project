import { Hono } from 'hono';
import { serve } from '@hono/node-server';
import { createNodeWebSocket } from '@hono/node-ws';
import type { WSContext } from 'hono/ws';
import type WebSocket from 'ws';
import stream from 'stream';
import * as k8s from '@kubernetes/client-node';

const SERVICE_NAME = "terminal";

const kc = new k8s.KubeConfig();
kc.loadFromDefault();
const k8sExec = new k8s.Exec(kc);

const app = new Hono();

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
}

const INACTIVITY_LIMIT_MS = 10 * 60 * 1000; // 10 Minutes
const PING_INTERVAL_MS = 1 * 60 * 1000; // 1 Minutes

const activeSockets = new Set<ExtendedWebSocket>();

setInterval(() => {
    const now = Date.now();
    
    activeSockets.forEach((ws) => {
        if (ws.isAlive === false) {
            activeSockets.delete(ws);
            return ws.terminate();
        }

        if (now - ws.lastActivityTime > INACTIVITY_LIMIT_MS) {
            ws.send('\r\n\x1b[31mSession closed due to inactivity.\x1b[0m\r\n');
            activeSockets.delete(ws);
            return ws.close();
        }

        ws.isAlive = false;
        ws.ping();
    });
}, PING_INTERVAL_MS);

app.get('/terminal', upgradeWebSocket(c => {
    const podName = c.req.query('pod') || "";
    const namespace = c.req.query('ns') || 'apps';
    const containerName = '';
    const entry = c.req.query('entry') || '/bin/bash';

    const stdin = new stream.PassThrough();

    return {
        onOpen(_event: Event, ws: WSContext) {
            const wsStream = new WebSocketWritableStream(ws);

            const rawSocket = ws.raw as ExtendedWebSocket;
            if (rawSocket && typeof rawSocket.on === 'function') {
                rawSocket.isAlive = true;
                rawSocket.lastActivityTime = Date.now();
                activeSockets.add(rawSocket);
                
                rawSocket.on('pong', () => {
                    rawSocket.isAlive = true;
                });
            }

            k8sExec.exec(
                namespace,
                podName,
                containerName,
                [entry],
                wsStream, 
                wsStream, 
                stdin,
                true,
                (status: k8s.V1Status) => {
                    ws.send(`\r\nSession closed with status: ${status.status}\r\n`);
                    ws.close();
                }
            ).catch((err: Error) => {
                ws.send(`\r\nExecution failed: ${err.message}\r\n`);
                ws.close();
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
            }
            ws.send(`\r\nSession closed with status: 1000\r\n`);
            stdin.end();
        }
    };
}));

const server = serve({ fetch: app.fetch, port: 3002 }, (info) => {
    console.log(`terminal gateway active on port ${info.port}`);
});
injectWebSocket(server);