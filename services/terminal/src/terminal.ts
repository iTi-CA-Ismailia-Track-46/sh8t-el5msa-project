import { Hono } from 'hono';
import { serve } from '@hono/node-server';
import { createNodeWebSocket } from '@hono/node-ws';
import stream from 'stream';
import * as k8s from '@kubernetes/client-node';

const SERVICE_NAME = "terminal";

const kc = new k8s.KubeConfig();
kc.loadFromDefault();
const k8sExec = new k8s.Exec(kc);

const app = new Hono();

const { injectWebSocket, upgradeWebSocket } = createNodeWebSocket({ app });

app.get("/health", c => {
  return c.json({ status: "ok", service: SERVICE_NAME})
})

app.get('/terminal', upgradeWebSocket(c => {
    const podName = c.req.query('pod') || "";
    const namespace = c.req.query('ns') || 'apps';
    const containerName = ''  // || c.req.query('container') If we implement #48
    const entry = c.req.query('entry') || '/bin/sh';

    const stdin = new stream.PassThrough();
    const stdout = new stream.PassThrough();
    const stderr = new stream.PassThrough();

    return {
        onOpen(_event, ws) {
            stdout.on('data', (chunk) => ws.send(chunk.toString()));
            stderr.on('data', (chunk) => ws.send(chunk.toString()));

            k8sExec.exec(
                namespace,
                podName,
                containerName,
                [entry],
                stdout,
                stderr,
                stdin,
                true,
                (status) => {
                    ws.send(`\r\nSession closed with status: ${status.status}\r\n`);
                    ws.close();
                }
            ).catch((err) => {
                ws.send(`\r\nExecution failed: ${err.message}\r\n`);
                ws.close();
            });

        },
        onMessage(event, ws) {
            const message = String(event.data);
            stdin.write(message + '\r');
        },
        onClose() {
            stdin.end();
        }
    };
}));

const server = serve({ fetch: app.fetch, port: 3002 }, (info) => {
    console.log(`terminal gateway active on port ${info.port}`);
});
injectWebSocket(server);