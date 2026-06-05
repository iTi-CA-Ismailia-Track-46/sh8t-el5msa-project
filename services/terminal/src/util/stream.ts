import type { WSContext } from "hono/ws";
import stream from "stream";

export class WebSocketWritableStream extends stream.Writable {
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
