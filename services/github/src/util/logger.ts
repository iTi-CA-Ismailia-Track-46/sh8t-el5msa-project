import pino from 'pino';
import { SERVICE_NAME, LOG_FORMAT } from './env';

export const logger = pino({
	level: process.env.LOG_LEVEL ?? 'info',
	messageKey: 'message',
	base: {
		'@version': '1',
		service: SERVICE_NAME,
		version: process.env.npm_package_version ?? 'unknown',
		env: process.env.NODE_ENV ?? 'development'
	},
	timestamp: () => `,"@timestamp":"${new Date().toISOString()}"`,
	formatters: {
		bindings: () => ({}),
		level: (label) => ({ level: label.toUpperCase() })
	},
	...(LOG_FORMAT === 'pretty' && {
		transport: {
			target: 'pino-pretty',
			options: { colorize: true, translateTime: 'SYS:standard' }
		}
	})
});

export type Logger = pino.Logger;
