export const CORRELATION_ID_HEADER = "x-correlation-id";
export const REQUEST_ID_HEADER = "x-request-id";
export const SERVICE_NAME = "terminal";
export const LOG_FORMAT = (
  process.env.LOG_FORMAT ??
  (process.env.NODE_ENV === "production" ? "json" : "pretty")
).toLowerCase();

export const TERMINAL_SECRET = (() => {
  const raw = process.env.TERMINAL_SECRET;
  if (!raw) {
    console.error("TERMINAL_SECRET env var is not set — exiting");
    process.exit(1);
  }
  return new TextEncoder().encode(raw);
})();

export const INACTIVITY_LIMIT_MS = 10 * 60 * 1000; // 10 Minutes
export const PING_INTERVAL_MS = 1 * 60 * 1000; // 1 Minute
export const MAX_CONCURRENT_SESSIONS = 2;
export const TOKEN_RESET_MS = 90 * 1000; // 90s

export const DENIED_NAMESPACES = new Set([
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

export const ALLOWED_ENTRYPOINTS = new Set([
  "/bin/bash",
  "/bin/sh",
  "/bin/ash",
  "/bin/zsh",
  "/usr/bin/bash",
  "/usr/bin/sh",
  "/usr/bin/zsh",
]);
