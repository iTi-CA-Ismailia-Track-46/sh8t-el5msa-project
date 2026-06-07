import type { Env } from 'hono';
import type { Logger } from 'pino';
import type WebSocket from 'ws';

export type TokenBody = {
	userId: string;
	namespace: string;
	deploymentName: string;
	containerName: string;
	entry: string;
};

export type TerminalTokenPayload = TokenBody & {
	jti: string;
};

export interface ExtendedWebSocket {
	send(data: string | Uint8Array): number;
	close(code?: number, reason?: string): void;
	ping(data?: string | Uint8Array): number;
	terminate?(): void; // Optional for compatibility
}

export interface SessionMetadata {
	isAlive: boolean;
	lastActivityTime: number;
	userId: string;
}
type Variables = TerminalTokenPayload & {
	log: Logger;
	correlationId: string;
};

export interface HonoEnv extends Env {
	Variables: Variables;
}

export type Terminal = {
	write: (message: string) => void;
	end: () => void;
};
