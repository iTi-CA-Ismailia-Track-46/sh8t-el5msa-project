import type { RequestHandler } from './$types';
import { error } from '@sveltejs/kit';

export const GET: RequestHandler = async (event) => {
	const { request, locals, platform } = event;

	if (!locals.token) {
		throw error(401, 'Unauthorized');
	}

	const url = new URL(request.url);
	const connectionUrl = url.searchParams.get('target');

	if (!connectionUrl) {
		throw error(400, 'Missing target connection URL');
	}

	if (platform?.server?.upgrade) {
		const upgraded = platform.server.upgrade(platform.request, {
			data: {
				connectionUrl: connectionUrl
			}
		});

		if (upgraded) {
			return new Response(null, { status: 101 });
		}
	}

	throw error(500, 'Failed to upgrade WebSocket or unsupported environment');
};
