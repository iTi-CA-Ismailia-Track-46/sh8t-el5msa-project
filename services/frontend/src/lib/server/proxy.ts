import { ACCESS_COOKIE } from '$lib/auth/cookies';
import { getOrCreateCorrelationId, logHttp, setCorrelationHeaders } from '$lib/server/logger';
import type { RequestEvent } from '@sveltejs/kit';

export const proxyJson = async (
	event: RequestEvent,
	url: string,
	method: 'GET' | 'POST' | 'PUT' | 'DELETE' | 'PATCH'
): Promise<Response> => {
	const { request, locals } = event;
	const correlationId = getOrCreateCorrelationId(request);
	const startedAt = Date.now();
	const headers = new Headers();

	if (locals.token) {
		headers.set('authorization', `Bearer ${locals.token}`);
	}

	const cookieHeader = request.headers.get('cookie');
	if (cookieHeader) {
		headers.set('cookie', cookieHeader);
	}
	setCorrelationHeaders(headers, correlationId);

	let body: string | undefined;
	if (method === 'POST' || method === 'PUT' || method === 'PATCH') {
		body = await request.text();
		if (body) {
			headers.set('content-type', 'application/json');
		}
	}

	let upstream: Response;
	try {
		const targetUrl = new URL(url);
		const sourceUrl = new URL(request.url);
		sourceUrl.searchParams.forEach((value, key) => {
			targetUrl.searchParams.append(key, value);
		});

		upstream = await fetch(targetUrl.toString(), {
			method,
			headers,
			body
		});
	} catch (error) {
		logHttp('error', {
			correlationId,
			method,
			path: new URL(url).pathname,
			status: 502,
			durationMs: Date.now() - startedAt,
			error: error instanceof Error ? error.message : String(error)
		});
		throw error;
	}

	const responseHeaders = new Headers();
	const contentType = upstream.headers.get('content-type');
	if (contentType) {
		responseHeaders.set('content-type', contentType);
	}
	setCorrelationHeaders(responseHeaders, correlationId);

	const setCookie = upstream.headers.get('set-cookie');
	if (setCookie) {
		responseHeaders.set(
			'set-cookie',
			setCookie.replace(/Path=\/api\/v1\/auth\/refresh/gi, 'Path=/api/auth/refresh')
		);
	}

	const status = upstream.status;
	const level = status >= 500 ? 'error' : status >= 400 ? 'warn' : 'info';
	logHttp(level, {
		correlationId,
		method,
		path: new URL(url).pathname,
		status,
		durationMs: Date.now() - startedAt
	});

	return new Response(upstream.body, {
		status: upstream.status,
		headers: responseHeaders
	});
};
