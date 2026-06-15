import type { RequestHandler } from './$types';
import { error } from '@sveltejs/kit';

export const GET: RequestHandler = async ({ request, locals, platform }) => {
	if (!locals.token) {
		throw error(401, 'Unauthorized');
	}

	const url = new URL(request.url);
	const connectionUrl = url.searchParams.get('target');

	if (!connectionUrl) {
		throw error(400, 'Missing target connection URL');
	}

	if (!platform?.markForUpgrade) {
		throw error(500, 'WebSocket upgrade is not supported in this environment.');
	}

	return platform.markForUpgrade(new Response('WebSocket upgrade failed.', { status: 500 }), {
		open(ws) {
			const targetWs = new WebSocket(connectionUrl);
			const pingInterval = setInterval(() => {
				if (ws.readyState === 1) {
					// 1 is OPEN
					ws.ping();
				}
			}, 20000); // 20 seconds

			// @ts-expect-error Should be there
			ws.data.targetWs = targetWs;
			// @ts-expect-error Should be there
			ws.data.pingInterval = pingInterval;

			targetWs.addEventListener('message', (event) => {
				if (ws.readyState === WebSocket.OPEN) {
					ws.send(event.data);
				}
			});

			targetWs.addEventListener('close', (event) => {
				if (ws.readyState === WebSocket.OPEN) {
					ws.close(event.code, event.reason);
				}
			});

			targetWs.addEventListener('error', () => {
				if (ws.readyState === WebSocket.OPEN) {
					ws.close(1011, 'Proxy connection error');
				}
			});
		},
		message(ws, message) {
			// @ts-expect-error Should be there
			const { targetWs } = ws.data;
			if (targetWs.readyState === targetWs.OPEN) {
				targetWs.send(message);
			}
		},
		close(ws, code, reason) {
			// @ts-expect-error Should be there
			const { targetWs, pingInterval } = ws.data;
			if (pingInterval) clearInterval(pingInterval);

			if (
				targetWs &&
				targetWs.readyState !== targetWs.CLOSED &&
				targetWs.readyState !== targetWs.CLOSING
			) {
				targetWs.close(code, reason);
			}
		}
	});
};
