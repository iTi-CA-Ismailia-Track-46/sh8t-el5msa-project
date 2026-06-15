import { Scalar } from '@scalar/hono-api-reference';
import { logger } from './util/logger';
import { api } from './api/index';
import { correlationIdMiddleware, requestLogger } from './api/middlewares';
import type { AppBindings } from './util/types';
import { OpenAPIHono } from '@hono/zod-openapi';
import { githubWebhook, githubInternalWebhook, health } from './api/handlers';

const PORT = Number(process.env.PORT) || 3001;

const app = new OpenAPIHono<AppBindings>();

app.use(correlationIdMiddleware);
app.use(requestLogger);

app.route('/internal', api);

// Routes
app.get('/health', health);
app.post('/webhook/github', githubWebhook);
app.post('/webhook/github/internal', githubInternalWebhook);

// OpenAPI JSON
app.doc('/openapi.json', {
	openapi: '3.0.0',
	info: {
		version: '1.0.0',
		title: 'GitHub Apps Webhook Service'
	}
});

// Scalar UI
app.get(
	'/docs',
	Scalar({
		spec: {
			url: '/openapi.json'
		}
	})
);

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
	port: PORT,
	fetch: app.fetch
};

logger.info({ port: PORT }, 'GitHub Apps Webhook Service starting');
