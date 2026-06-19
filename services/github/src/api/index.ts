import * as routes from './routes';
import * as handlers from './handlers';
import { OpenAPIHono } from '@hono/zod-openapi';
import { type AppBindings } from '../util/types';

export const api = new OpenAPIHono<AppBindings>();

api.openapi(routes.verifyRepo, handlers.verifyRepo);
api.openapi(routes.getRepositories, handlers.getRepositories);
api.openapi(routes.getUser, handlers.getUser);
api.openapi(routes.getToken, handlers.getToken);
api.openapi(routes.reportIssue, handlers.reportIssue);
