import { randomUUID } from 'node:crypto';

const SERVICE = 'frontend';
const CORRELATION_ID_HEADER = 'x-correlation-id';
const REQUEST_ID_HEADER = 'x-request-id';
const LOG_FORMAT = (process.env.LOG_FORMAT ?? 'json').toLowerCase();

type LogLevel = 'info' | 'warn' | 'error';

export const writeLog = (level: LogLevel, payload: Record<string, unknown>): void => {
	const timestamp = new Date().toISOString();
	const normalizedLevel = level.toUpperCase();

	if (LOG_FORMAT === 'pretty') {
		console[level](
			`[${timestamp}] ${normalizedLevel} service=${SERVICE} ${JSON.stringify(payload)}`
		);
		return;
	}

	console[level](
		JSON.stringify({
			'@timestamp': timestamp,
			'@version': '1',
			level: normalizedLevel,
			service: SERVICE,
			...payload
		})
	);
};

export const getOrCreateCorrelationId = (request: Request): string =>
	request.headers.get(CORRELATION_ID_HEADER) ??
	request.headers.get(REQUEST_ID_HEADER) ??
	randomUUID();

export const setCorrelationHeaders = (headers: Headers, correlationId: string): void => {
	headers.set(CORRELATION_ID_HEADER, correlationId);
	headers.set(REQUEST_ID_HEADER, correlationId);
};

export const logHttp = (
	level: LogLevel,
	payload: {
		message?: string;
		correlationId: string;
		method: string;
		path: string;
		status: number;
		durationMs: number;
		error?: string;
	}
): void => {
	writeLog(level, { message: payload.message ?? 'http_request_completed', ...payload });
};
