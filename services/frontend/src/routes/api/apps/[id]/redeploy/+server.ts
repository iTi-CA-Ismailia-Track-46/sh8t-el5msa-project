import { CRUD_API_BASE_URL } from '$lib/server/config';
import { proxyJson } from '$lib/server/proxy';
import type { RequestHandler } from './$types';

export const POST: RequestHandler = async (event) =>
	proxyJson(event, `${CRUD_API_BASE_URL}/apps/${event.params.id}/redeploy`, 'POST');
