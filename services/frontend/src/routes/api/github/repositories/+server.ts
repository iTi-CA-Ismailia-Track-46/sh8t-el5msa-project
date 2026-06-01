import { CRUD_API_BASE_URL } from '$lib/server/config';
import { proxyJson } from '$lib/server/proxy';
import type { RequestHandler } from './$types';

export const GET: RequestHandler = async (event) => {
	const targetUrl = new URL(`${CRUD_API_BASE_URL}/github/repositories`);
	return proxyJson(event, targetUrl.toString(), 'GET');
};
