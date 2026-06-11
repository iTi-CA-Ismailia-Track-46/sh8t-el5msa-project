import { Scalar } from '@scalar/hono-api-reference';
import { health, githubWebhook } from './handlers';
import * as routes from './routes';
import * as handlers from './handlers';
import { OpenAPIHono } from '@hono/zod-openapi';
import { type AppBindings } from '../util/types';

export const api = new OpenAPIHono<AppBindings>();

// Routes
api.get('/health', health);
api.post('/webhook/github', githubWebhook);

api.openapi(routes.verifyRepo, handlers.verifyRepo);
api.openapi(routes.getRepositories, handlers.getRepositories);
api.openapi(routes.getUser, handlers.getUser);
api.openapi(routes.getToken, handlers.getToken);

// OpenAPI JSON
api.doc('/openapi.json', {
	openapi: '3.0.0',
	info: {
		version: '1.0.0',
		title: 'GitHub Apps Webhook Service'
	}
});

// Scalar UI
api.get(
	'/docs',
	Scalar({
		spec: {
			url: '/openapi.json'
		}
	})
);
