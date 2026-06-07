import { CRUD_API_BASE_URL } from '$lib/server/config';
import { proxyJson } from '$lib/server/proxy';
import type { RequestHandler } from './$types';

export const DELETE: RequestHandler = async (event) =>
	proxyJson(
		event,
		`${CRUD_API_BASE_URL}/apps/${event.params.id}/env/${encodeURIComponent(event.params.key)}`,
		'DELETE'
	);
