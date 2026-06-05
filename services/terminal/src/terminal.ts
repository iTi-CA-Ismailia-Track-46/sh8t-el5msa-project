import { Hono } from "hono";
import type { WSContext } from "hono/ws";
import type WebSocket from "ws";
import stream from "stream";
import * as k8s from "@kubernetes/client-node";
import * as jwt from "jose";
import { nanoid } from "nanoid";
import { randomUUID } from "crypto";
import pino from "pino";
import pretty from "pino-pretty";
import { type tokenBody, type TerminalTokenPayload } from "./types";
import { upgradeWebSocket, websocket } from "hono/bun";

type Variables = TerminalTokenPayload & {
    log: pino.Logger;
    correlationId: string;
};

const CORRELATION_ID_HEADER = "x-correlation-id";
const REQUEST_ID_HEADER = "x-request-id";
const SERVICE_NAME = "terminal";
const LOG_FORMAT = (
    process.env.LOG_FORMAT ??
    (process.env.NODE_ENV === "production" ? "json" : "pretty")
).toLowerCase();

const pinoConfig = {
    level: process.env.LOG_LEVEL ?? "info",
    messageKey: "message",
    base: {
        "@version": "1",
        service: SERVICE_NAME,
        version: process.env.npm_package_version ?? "unknown",
        env: process.env.NODE_ENV ?? "development",
    },
    timestamp: () => `,"@timestamp":"${new Date().toISOString()}"`,
    formatters: {
        bindings: () => ({}),
        level: (label: string) => ({ level: label.toUpperCase() }),
    },
};

const logger =
    LOG_FORMAT === "pretty"
        ? pino(
              pinoConfig,
              pretty({ colorize: true, translateTime: "SYS:standard" }),
          )
        : pino(pinoConfig);

const kc = new k8s.KubeConfig();
kc.loadFromDefault();
const coreApi = kc.makeApiClient(k8s.CoreV1Api);
const appsApi = kc.makeApiClient(k8s.AppsV1Api);
const k8sExec = new k8s.Exec(kc);

const app = new Hono<{
    Variables: Variables;
}>();

/** Attach a per-request logger with a unique request ID. */
app.use(async (c, next) => {
    const correlationId =
        c.req.header(CORRELATION_ID_HEADER) ??
        c.req.header(REQUEST_ID_HEADER) ??
        randomUUID();

    const reqLogger = logger.child({
        correlationId,
        method: c.req.method,
        path: c.req.path,
    });

    c.set("log", reqLogger);
    c.set("correlationId", correlationId);

    c.res.headers.set(CORRELATION_ID_HEADER, correlationId);
    c.res.headers.set(REQUEST_ID_HEADER, correlationId);

    await next();
});

/** Log every completed request with timing. */
app.use(async (c, next) => {
    const start = Date.now();
    await next();
    const log = c.get("log") ?? logger;
    const status = c.res.status;
    const path = c.req.path;
    let level: "info" | "warn" | "error" | "debug" =
        status >= 500 ? "error" : status >= 400 ? "warn" : "info";

    if (path === "/health" || path === "/ready" || path === "/readyz") {
        level = "debug";
    }

    log[level](
        { statusCode: status, durationMs: Date.now() - start },
        "Request completed",
    );
});

app.get("/health", (c) => {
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
        callback: (error?: Error | null) => void,
    ): void {
        if (this.ws.readyState !== 1) {
            return callback(new Error("WebSocket connection is closed."));
        }

        try {
            const rawSocket = this.ws.raw as any;

            if (rawSocket && typeof rawSocket.send === "function") {
                rawSocket.send(chunk);
                callback(null);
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
    "kube-system",
    "sh8t-el5msa",
    "observability",
    "storage",
    "tigera-operator",
    "nginx-gateway",
    "cert-manager",
    "gateway",
    "calico-apiserver",
    "calico-system",
]);

const ALLOWED_ENTRYPOINTS = new Set([
    "/bin/bash",
    "/bin/sh",
    "/bin/ash",
    "/bin/zsh",
    "/usr/bin/bash",
    "/usr/bin/sh",
    "/usr/bin/zsh",
]);

const usedTokens = new Set<string>();
setInterval(() => usedTokens.clear(), 90 * 1000);

const TERMINAL_SECRET = (() => {
    const raw = process.env.TERMINAL_SECRET;
    if (!raw) {
        logger.fatal("TERMINAL_SECRET env var is not set — exiting");
        process.exit(1);
    }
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
            ws.send("\r\n\x1b[31mSession closed due to inactivity.\x1b[0m\r\n");
            activeSockets.delete(ws);
            decrementUserCount(ws.userId);
            return ws.close();
        }

        ws.isAlive = false;
        ws.ping();
    });
}, PING_INTERVAL_MS);

app.post("/token", async (c) => {
    const log = c.get("log");
    let body: tokenBody;
    try {
        body = await c.req.json();
    } catch {
        log.warn("Invalid JSON body in /token request");
        return c.json({ error: "Invalid JSON body" }, 400);
    }

    const { userId, namespace, entry, deploymentName } = body;

    if (!userId || !deploymentName || !namespace) {
        log.warn({ body }, "Missing required fields in /token request");
        return c.json({ error: "Missing required fields" }, 400);
    }
    if (DENIED_NAMESPACES.has(namespace)) {
        log.warn({ namespace, userId }, "Access denied to protected namespace");
        return c.json({ error: "You don't have access to this project" }, 403);
    }

    if (entry && !ALLOWED_ENTRYPOINTS.has(entry)) {
        log.warn({ entry }, "Invalid entry point requested");
        return c.json({ error: "Invalid entry point" }, 400);
    }

    const token = await new jwt.SignJWT(body)
        .setProtectedHeader({ alg: "HS256" })
        .setIssuedAt()
        .setExpirationTime("1m")
        .setJti(nanoid())
        .sign(TERMINAL_SECRET);

    log.info({ userId, deploymentName, namespace }, "Terminal token generated");
    return c.json({ token }, 200);
});

app.get(
    "/terminal",
    async (c, next) => {
        const log = c.get("log");
        const token = c.req.query("token");
        if (!token) {
            log.warn("Missing token in /terminal request");
            return c.text("401 Unauthorized: Missing token", 401);
        }

        let payload: TerminalTokenPayload;
        try {
            const result = await jwt.jwtVerify(token, TERMINAL_SECRET);
            payload = result.payload as TerminalTokenPayload;
        } catch (err) {
            log.warn({ err }, "Invalid or expired token in /terminal request");
            return c.text("401 Unauthorized: Invalid or expired token", 401);
        }

        if (!payload.jti || usedTokens.has(payload.jti)) {
            log.warn({ jti: payload.jti }, "Token already used");
            return c.text("401 Unauthorized: Token already used", 401);
        }
        usedTokens.add(payload.jti);

        const currentCount = userConnectionCounts.get(payload.userId) || 0;
        if (currentCount >= MAX_CONCURRENT_SESSIONS) {
            log.warn(
                { userId: payload.userId },
                "Max concurrent sessions reached",
            );
            return c.text(
                "Too Many Requests: You are only allowd 2 active terminals simultaneously.",
                429,
            );
        }

        c.set("userId", payload.userId);
        c.set("deploymentName", payload.deploymentName);
        c.set("namespace", payload.namespace);
        c.set("entry", payload.entry);
        c.set("containerName", payload.containerName);

        await next();
    },

    upgradeWebSocket((c) => {
        const log = c.get("log");
        const deploymentName = c.get("deploymentName") || "";
        const namespace = c.get("namespace") || "apps";
        const containerName = c.get("containerName") || (undefined as any);
        const entry = c.get("entry") || "/bin/bash";
        const userId = c.get("userId") as string;

        let stdin = new stream.PassThrough();

        return {
            async onOpen(_event: Event, ws: WSContext) {
                let wsStream = new WebSocketWritableStream(ws);
                const rawSocket = ws.raw as ExtendedWebSocket;

                if (rawSocket && typeof rawSocket.on === "function") {
                    rawSocket.isAlive = true;
                    rawSocket.lastActivityTime = Date.now();
                    rawSocket.userId = userId;
                    activeSockets.add(rawSocket);

                    const currentCount = userConnectionCounts.get(userId) || 0;
                    userConnectionCounts.set(userId, currentCount + 1);

                    rawSocket.on("pong", () => {
                        rawSocket.isAlive = true;
                    });
                }

                log.info(
                    { userId, deploymentName, namespace, containerName, entry },
                    "Terminal session opening",
                );

                let podName: string;
                let resolvedContainerName = containerName;

                try {
                    const deploy = await appsApi.readNamespacedDeployment({
                        name: deploymentName,
                        namespace,
                    });

                    if (!resolvedContainerName) {
                        resolvedContainerName =
                            deploy.spec?.template.spec?.containers[0]?.name;
                    }

                    const selector = deploy.spec?.selector?.matchLabels;
                    if (!selector) {
                        throw new Error(
                            `No selector found for deployment ${deploymentName}`,
                        );
                    }

                    const labelSelector = Object.entries(selector)
                        .map(([k, v]) => `${k}=${v}`)
                        .join(",");

                    const pods = await coreApi.listNamespacedPod({
                        namespace,
                        labelSelector,
                    });

                    const runningPod = pods.items.find(
                        (p: k8s.V1Pod) => p.status?.phase === "Running",
                    );
                    if (!runningPod || !runningPod.metadata?.name) {
                        throw new Error(
                            `No running pods found for deployment ${deploymentName}`,
                        );
                    }

                    podName = runningPod.metadata.name;
                } catch (err) {
                    log.error(
                        { err, deploymentName },
                        "Failed to find pod for deployment",
                    );
                    ws.send(
                        `\r\nError finding pod for deployment ${deploymentName}: ${err instanceof Error ? err.message : String(err)}\r\n`,
                    );
                    ws.close();
                    return;
                }

                const runExec = async (
                    resolvedEntry: string,
                    isFallback = false,
                ) => {
                    if (isFallback) {
                        stdin = new stream.PassThrough();
                        wsStream = new WebSocketWritableStream(ws);
                    }

                    try {
                        await k8sExec.exec(
                            namespace,
                            podName,
                            resolvedContainerName,
                            [resolvedEntry],
                            wsStream,
                            wsStream,
                            stdin,
                            true,
                            (status: k8s.V1Status) => {
                                log.info(
                                    {
                                        userId,
                                        status: status.status,
                                        k8sMessage: status.message,
                                    },
                                    "Terminal session closed by Kubernetes",
                                );

                                if (
                                    status.status === "Failure" &&
                                    !isFallback &&
                                    resolvedEntry !== "/bin/sh"
                                ) {
                                    log.warn(
                                        {
                                            entry: resolvedEntry,
                                            fallback: "/bin/sh",
                                        },
                                        "Entry failed, trying fallback",
                                    );
                                    ws.send(
                                        `\r\n\x1b[33m${resolvedEntry} failed or not found, retrying with /bin/sh...\x1b[0m\r\n`,
                                    );

                                    runExec("/bin/sh", true).catch((err) => {
                                        log.error(
                                            { err },
                                            "Fallback failed to connect",
                                        );
                                    });
                                    return;
                                }

                                ws.send(
                                    `\r\nSession closed with status: ${status.status}\r\n`,
                                );
                                ws.close();
                            },
                        );
                    } catch (err) {
                        log.error(
                            { err, entry: resolvedEntry },
                            "Network error starting terminal session",
                        );
                        ws.send(
                            `\r\nConnection failed: ${err instanceof Error ? err.message : String(err)}\r\n`,
                        );
                        ws.close();
                    }
                };

                runExec(entry);
            },
            onMessage(event: MessageEvent, ws: WSContext) {
                const rawSocket = ws.raw as ExtendedWebSocket;
                if (rawSocket) {
                    rawSocket.lastActivityTime = Date.now();
                }

                const message = String(event.data).replace(/\n/g, "\r");
                stdin.write(message);
            },
            onClose(_event: Event, ws: WSContext) {
                const rawSocket = ws.raw as ExtendedWebSocket;
                if (rawSocket) {
                    activeSockets.delete(rawSocket);
                    decrementUserCount(rawSocket.userId);
                }
                stdin.end();
            },
        };
    }),
);

app.onError((err, c) => {
    const log = c.get("log") ?? logger;
    log.error({ err }, "Unhandled application error");
    return c.json({ error: "Internal server error" }, 500);
});

for (const signal of ["SIGINT", "SIGTERM"] as const) {
    process.on(signal, () => {
        logger.info({ signal }, "Shutting down gracefully");
        process.exit(0);
    });
}

process.on("unhandledRejection", (reason) => {
    logger.error({ reason }, "Unhandled promise rejection");
});

process.on("uncaughtException", (err) => {
    logger.fatal({ err }, "Uncaught exception — exiting");
    process.exit(1);
});

export default {
    fetch: app.fetch,
    port: 3002,
    websocket,
};
