import { Hono } from 'hono';
import type { HonoEnv } from './util/types';
import { correlationIdMiddleware, requestLogger } from './middleware/logging';
import { SERVICE_NAME, INACTIVITY_LIMIT_MS } from './util/env';
import { tokenHandler } from './handlers/token';
import { verifyTokenMiddleware } from './middleware/token';
import { terminalHandler } from './handlers/terminal';
import { logger } from './util/logger';
import { websocket } from 'hono/bun';
import { sessionManager } from './services/session';
import { tokenStore } from './services/token-store';

const app = new Hono<HonoEnv>();

sessionManager.startCleanupCron();
tokenStore.startClearTokensCron();

app.use(correlationIdMiddleware);
app.use(requestLogger);

app.post('/token', tokenHandler);
app.get('/terminal', verifyTokenMiddleware, terminalHandler);

app.get('/health', (c) => {
	return c.json({ status: 'ok', service: SERVICE_NAME });
});

app.onError((err, c) => {
	const log = c.get('log') ?? logger;
	log.error({ err }, 'Unhandled application error');
	return c.json({ error: 'Internal server error' }, 500);
});

for (const signal of ['SIGINT', 'SIGTERM'] as const) {
	process.on(signal, () => {
		logger.info({ signal }, 'Shutting down gracefully');
		process.exit(0);
	});
}

process.on('unhandledRejection', (reason) => {
	logger.error({ reason }, 'Unhandled promise rejection');
});

process.on('uncaughtException', (err) => {
	logger.fatal({ err }, 'Uncaught exception — exiting');
	process.exit(1);
});

export default {
	fetch: app.fetch,
	port: 3002,
	websocket: {
		...websocket,
		idleTimeout: Math.ceil(INACTIVITY_LIMIT_MS / 1000)
	}
};
