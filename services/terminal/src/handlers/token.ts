import type { Handler } from "hono";
import type { HonoEnv, TokenBody } from "../util/types";
import {
  ALLOWED_ENTRYPOINTS,
  DENIED_NAMESPACES,
  TERMINAL_SECRET,
} from "../util/env";
import { SignJWT } from "jose";
import { nanoid } from "nanoid";

export const tokenHandler: Handler<HonoEnv> = async (c) => {
  const log = c.get("log");
  let body: TokenBody;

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

  const token = await new SignJWT(body)
    .setProtectedHeader({ alg: "HS256" })
    .setIssuedAt()
    .setExpirationTime("1m")
    .setJti(nanoid())
    .sign(TERMINAL_SECRET);

  log.info({ userId, deploymentName, namespace }, "Terminal token generated");
  return c.json({ token }, 200);
};
