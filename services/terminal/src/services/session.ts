import {
  INACTIVITY_LIMIT_MS,
  MAX_CONCURRENT_SESSIONS,
  PING_INTERVAL_MS,
} from "../util/env";
import type { ExtendedWebSocket } from "../util/types";

class SessionManager {
  private activeSockets = new Set<ExtendedWebSocket>();
  private userConnectionCounts = new Map<string, number>();

  public canUserConnect(userId: string): boolean {
    const conn = this.userConnectionCounts.get(userId) || 0;
    return conn < MAX_CONCURRENT_SESSIONS;
  }

  public addConnection(userId: string, ws: ExtendedWebSocket) {
    ws.isAlive = true;
    ws.lastActivityTime = Date.now();
    ws.userId = userId;
    this.activeSockets.add(ws);

    const currentCount = this.userConnectionCounts.get(userId) || 0;
    this.userConnectionCounts.set(userId, currentCount + 1);

    if (typeof ws.on === "function") {
      ws.on("pong", () => {
        ws.isAlive = true;
      });
    }
  }

  public removeSession(userId: string, ws: ExtendedWebSocket) {
    this.activeSockets.delete(ws);

    const current = this.userConnectionCounts.get(userId) || 0;
    if (current > 1) {
      this.userConnectionCounts.set(userId, current - 1);
    } else {
      this.userConnectionCounts.delete(userId);
    }
  }

  public registerActivity(ws: ExtendedWebSocket) {
    ws.lastActivityTime = Date.now();
  }

  public startCleanupCron() {
    setInterval(() => {
      const now = Date.now();

      this.activeSockets.forEach((ws) => {
        if (!ws.isAlive) {
          this.activeSockets.delete(ws);
          this.removeSession(ws.userId, ws);
          return ws.terminate();
        }

        if (now - ws.lastActivityTime > INACTIVITY_LIMIT_MS) {
          ws.send("\r\n\x1b[31mSession closed due to inactivity.\x1b[0m\r\n");
          this.activeSockets.delete(ws);
          this.removeSession(ws.userId, ws);
          return ws.close();
        }

        ws.isAlive = false;
        ws.ping();
      });
    }, PING_INTERVAL_MS);
  }
}

export const sessionManager = new SessionManager();
