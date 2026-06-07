import pino from "pino";
import pretty from "pino-pretty";
import { SERVICE_NAME, LOG_FORMAT } from "./env";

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

export const logger =
  LOG_FORMAT === "pretty"
    ? pino(
        pinoConfig,
        pretty({ colorize: true, translateTime: "SYS:standard" }),
      )
    : pino(pinoConfig);
