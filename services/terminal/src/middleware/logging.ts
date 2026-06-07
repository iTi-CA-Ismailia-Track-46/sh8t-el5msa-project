import { createMiddleware } from "hono/factory";
import { randomUUID } from "crypto";
import { CORRELATION_ID_HEADER, REQUEST_ID_HEADER } from "../util/env";
import { logger } from "../util/logger";

/** Attach a per-request logger with a unique request ID. */
export const correlationIdMiddleware = createMiddleware(async (c, next) => {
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
export const requestLogger = createMiddleware(async (c, next) => {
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
