import { CRUD_API_BASE_URL } from '$lib/server/config';
import { proxyJson } from '$lib/server/proxy';
import type { RequestHandler } from './$types';

export const GET: RequestHandler = async (event) => {
	const appId = event.params.appId;
	return proxyJson(event, `${CRUD_API_BASE_URL}/apps/${appId}/terminal`, 'GET');
};
