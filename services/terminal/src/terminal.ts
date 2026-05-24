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

app.get('/terminal', upgradeWebSocket(c => {
    const podName = c.req.query('pod') || "";
    const namespace = c.req.query('ns') || 'apps';
    const containerName = '';
    const entry = c.req.query('entry') || '/bin/bash';

    const stdin = new stream.PassThrough();

    return {
        onOpen(_event: Event, ws: WSContext) {
            const wsStream = new WebSocketWritableStream(ws);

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
        onMessage(event: MessageEvent, _: WSContext) {
            const message = String(event.data);
            stdin.write(message);
        },
        onClose(_event: Event, _ws: WSContext) {
            stdin.end();
        }
    };
}));

const server = serve({ fetch: app.fetch, port: 3002 }, (info) => {
    console.log(`terminal gateway active on port ${info.port}`);
});
injectWebSocket(server);