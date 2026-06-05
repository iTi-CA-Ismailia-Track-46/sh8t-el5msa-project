import { createApiClient } from '$lib/api/client';
import type { Handle } from '@sveltejs/kit';
import type { WebSocketHandler } from 'bun';
import { AUTH_API_BASE_URL, CRUD_API_BASE_URL } from '$lib/server/config';
import type { AuthApiResponse, TokenPair } from '$lib/types/api';
import { ACCESS_COOKIE, REFRESH_COOKIE, clearAuthCookies, setAuthCookies } from '$lib/auth/cookies';
import { Buffer } from 'node:buffer';
import { writeLog } from '$lib/server/logger';

const EXPIRY_LEEWAY_SECONDS = 30;

const decodeJwtPayload = (token: string): { exp?: number } | null => {
	try {
		const payload = token.split('.')[1];
		if (!payload) return null;

		const base64 = payload.replace(/-/g, '+').replace(/_/g, '/');
		const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
		const decoded = Buffer.from(padded, 'base64').toString('utf-8');

		const parsed = JSON.parse(decoded);
		if (!parsed.exp) {
			writeLog('warn', { message: 'JWT missing exp claim', parsed });
		}
		return parsed;
	} catch (err) {
		writeLog('error', {
			message: 'Failed to decode JWT',
			error: err instanceof Error ? err.message : String(err)
		});
		return null;
	}
};

const isTokenExpired = (token: string): boolean => {
	const payload = decodeJwtPayload(token);
	if (!payload?.exp) {
		writeLog('info', { message: 'Token considered expired because payload or exp is missing' });
		return true;
	}
	const expiresAtMs = payload.exp * 1000;
	const isExpired = expiresAtMs - Date.now() <= EXPIRY_LEEWAY_SECONDS * 1000;
	writeLog('info', {
		message: 'Token expiration check',
		expiresAt: new Date(expiresAtMs).toISOString(),
		isExpired
	});
	return isExpired;
};

const refreshTokens = async (refreshToken: string) => {
	writeLog('info', { message: 'Attempting to refresh token' });
	try {
		const response = await fetch(`${AUTH_API_BASE_URL}/auth/refresh`, {
			method: 'POST',
			headers: { 'Content-Type': 'application/json' },
			body: JSON.stringify({ refreshToken })
		});

		if (!response.ok) {
			writeLog('error', { message: 'Refresh token failed', status: response.status });
			return null;
		}

		const data = (await response.json()) as AuthApiResponse<TokenPair>;
		if (!data?.data?.accessToken || !data?.data?.refreshToken) {
			writeLog('error', { message: 'Refresh token response was missing tokens', data });
			return null;
		}

		writeLog('info', { message: 'Token refreshed successfully' });
		return data.data;
	} catch (err) {
		writeLog('error', {
			message: 'Exception during token refresh',
			error: err instanceof Error ? err.message : String(err)
		});
		return null;
	}
};

export const handle: Handle = async ({ event, resolve }) => {
	writeLog('info', { message: 'Handling request', path: event.url.pathname });
	const accessToken = event.cookies.get(ACCESS_COOKIE);
	const refreshToken = event.cookies.get(REFRESH_COOKIE);

	writeLog('info', {
		message: 'Cookies present',
		hasAccessToken: !!accessToken,
		hasRefreshToken: !!refreshToken
	});

	if (accessToken && !isTokenExpired(accessToken)) {
		writeLog('info', { message: 'Valid access token found, attaching to locals' });
		event.locals.token = accessToken;
	} else if (refreshToken) {
		writeLog('info', { message: 'Access token missing or expired, but refresh token exists' });
		const refreshed = await refreshTokens(refreshToken);
		if (refreshed) {
			setAuthCookies(event.cookies, refreshed);
			event.locals.token = refreshed.accessToken;
		} else {
			writeLog('info', { message: 'Clearing cookies because refresh failed' });
			clearAuthCookies(event.cookies);
			event.locals.token = null;
		}
	} else {
		writeLog('info', { message: 'No valid tokens found. Unauthenticated' });
		event.locals.token = null;
	}

	event.locals.api = createApiClient(event.fetch, CRUD_API_BASE_URL);
	event.locals.api.use({
		onRequest({ request }) {
			if (event.locals.token) {
				request.headers.set('Authorization', `Bearer ${event.locals.token}`);
			}
			return request;
		}
	});

	const response = await resolve(event);
	writeLog('info', {
		message: 'Completed request',
		path: event.url.pathname,
		status: response.status
	});
	return response;
};

interface SocketData {
	connectionUrl: string;
	backendWs?: WebSocket;
}

export const websocket: WebSocketHandler<SocketData> = {
	open(ws) {
		console.log('Client socket opened');
		const targetUrl = ws.data.connectionUrl;

		try {
			// Instantiate a backend terminal socket service connection
			const backendWs = new WebSocket(targetUrl);
			ws.data.backendWs = backendWs;

			backendWs.addEventListener('open', () => {
				console.log('Backend socket opened');
			});

			backendWs.addEventListener('message', (event) => {
				// ws.readyState is handled automatically by Bun, but we verify it's open
				ws.send(event.data);
			});

			backendWs.addEventListener('close', (event) => {
				console.log('Backend socket closed', event.code, event.reason);
				ws.close(event.code, event.reason);
			});

			backendWs.addEventListener('error', (err) => {
				console.error('Backend socket error:', err);
				ws.close(1011, 'Backend error');
			});
		} catch (err) {
			console.error('Failed to initiate proxy backend handshake:', err);
			ws.close(1011, 'Target initiation failed');
		}
	},

	// Pipe incoming data from the user client to the target backend
	message(ws, message) {
		const backendWs = ws.data.backendWs;
		if (backendWs && backendWs.readyState === WebSocket.OPEN) {
			backendWs.send(message);
		}
	},

	close(ws, code, reason) {
		console.log('Client socket closed', code, reason);
		const backendWs = ws.data.backendWs;
		if (backendWs && backendWs.readyState < WebSocket.CLOSING) {
			backendWs.close(code, reason);
		}
	}
};
