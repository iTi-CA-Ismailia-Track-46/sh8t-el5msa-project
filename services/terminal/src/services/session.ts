import { INACTIVITY_LIMIT_MS, MAX_CONCURRENT_SESSIONS, PING_INTERVAL_MS } from '../util/env';
import type { ExtendedWebSocket, SessionMetadata } from '../util/types';
import { logger } from '../util/logger';

class SessionManager {
	private activeSockets = new Set<ExtendedWebSocket>();
	private userConnectionCounts = new Map<string, number>();
	private socketMetadata = new WeakMap<ExtendedWebSocket, SessionMetadata>();

	public canUserConnect(userId: string): boolean {
		const conn = this.userConnectionCounts.get(userId) || 0;
		const canConnect = conn < MAX_CONCURRENT_SESSIONS;
		if (!canConnect) {
			logger.warn({ userId, currentConnections: conn }, 'User connection limit reached');
		}
		return canConnect;
	}

	public addConnection(userId: string, ws: ExtendedWebSocket) {
		this.socketMetadata.set(ws, {
			isAlive: true,
			lastActivityTime: Date.now(),
			userId
		});
		this.activeSockets.add(ws);

		const currentCount = this.userConnectionCounts.get(userId) || 0;
		this.userConnectionCounts.set(userId, currentCount + 1);

		logger.info({ userId, currentConnections: currentCount + 1 }, 'New session connection added');
	}

	public heartbeat(ws: ExtendedWebSocket) {
		const meta = this.socketMetadata.get(ws);
		if (meta) {
			meta.isAlive = true;
			logger.debug({ userId: meta.userId }, 'Heartbeat (pong) received');
		} else {
			logger.warn('Heartbeat received for unknown socket');
		}
	}

	public removeSession(userId: string, ws: ExtendedWebSocket) {
		const deleted = this.activeSockets.delete(ws);
		if (!deleted) return;

		this.socketMetadata.delete(ws);

		const current = this.userConnectionCounts.get(userId) || 0;
		if (current > 1) {
			this.userConnectionCounts.set(userId, current - 1);
		} else {
			this.userConnectionCounts.delete(userId);
		}
		logger.info(
			{ userId, remainingConnections: Math.max(0, current - 1) },
			'Session connection removed'
		);
	}

	public registerActivity(ws: ExtendedWebSocket) {
		const meta = this.socketMetadata.get(ws);
		if (meta) {
			meta.lastActivityTime = Date.now();
			meta.isAlive = true;
			logger.debug({ userId: meta.userId }, 'Activity registered');
		}
	}

	public startCleanupCron() {
		logger.info(
			{ pingIntervalMs: PING_INTERVAL_MS, inactivityLimitMs: INACTIVITY_LIMIT_MS },
			'Starting session cleanup cron'
		);
		setInterval(() => {
			const now = Date.now();

			this.activeSockets.forEach((ws) => {
				const meta = this.socketMetadata.get(ws);
				if (!meta) {
					this.activeSockets.delete(ws);
					return;
				}

				if (!meta.isAlive) {
					logger.info(
						{ userId: meta.userId },
						'Terminating inactive session (no pong received since last ping)'
					);
					this.removeSession(meta.userId, ws);
					return ws.close();
				}

				if (now - meta.lastActivityTime > INACTIVITY_LIMIT_MS) {
					logger.info(
						{ userId: meta.userId, lastActivity: new Date(meta.lastActivityTime).toISOString() },
						'Closing session due to inactivity'
					);
					ws.send('\r\n\x1b[31mSession closed due to inactivity.\x1b[0m\r\n');
					this.removeSession(meta.userId, ws);
					return ws.close();
				}

				meta.isAlive = false;
				ws.ping();
			});
		}, PING_INTERVAL_MS);
	}
}

export const sessionManager = new SessionManager();
