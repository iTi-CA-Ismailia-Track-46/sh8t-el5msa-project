import type { RouteConfig, RouteHandler } from '@hono/zod-openapi';
import type { Logger } from './logger';

export interface AppBindings {
	Variables: {
		log: Logger;
		correlationId: string;
	};
}

export type KappResult = { success: boolean; stdout: string; stderr: string };

export type AppRouteHandler<R extends RouteConfig> = RouteHandler<R, AppBindings>;
