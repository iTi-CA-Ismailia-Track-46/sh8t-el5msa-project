import { createMiddleware } from "hono/factory";
import type { TerminalTokenPayload } from "../util/types";
import { TERMINAL_SECRET } from "../util/env";
import { jwtVerify } from "jose";
import { tokenStore } from "../services/token-store";
import { sessionManager } from "../services/session";

export const verifyTokenMiddleware = createMiddleware(async (c, next) => {
  const log = c.get("log");
  const token = c.req.query("token");
  if (!token) {
    log.warn("Missing token in /terminal request");
    return c.text("401 Unauthorized: Missing token", 401);
  }

  let payload: TerminalTokenPayload;
  try {
    const result = await jwtVerify(token, TERMINAL_SECRET);
    payload = result.payload as TerminalTokenPayload;
  } catch (err) {
    log.warn({ err }, "Invalid or expired token in /terminal request");
    return c.text("401 Unauthorized: Invalid or expired token", 401);
  }

  if (!payload.jti || tokenStore.isTokenUsed(payload.jti)) {
    log.warn({ jti: payload.jti }, "Token already used");
    return c.text("401 Unauthorized: Token already used", 401);
  }

  tokenStore.addToken(payload.jti);

  if (!sessionManager.canUserConnect(payload.userId)) {
    log.warn({ userId: payload.userId }, "Max concurrent sessions reached");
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
});
