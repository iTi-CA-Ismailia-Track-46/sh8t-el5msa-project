import { CRUD_API_BASE_URL } from '$lib/server/config';
import { proxyJson } from '$lib/server/proxy';
import type { RequestHandler } from './$types';

export const POST: RequestHandler = async (event) => {
	const targetUrl = new URL(`${CRUD_API_BASE_URL}/users`);
	return proxyJson(event, targetUrl.toString(), 'POST');
};
