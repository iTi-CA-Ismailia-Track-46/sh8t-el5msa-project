import { AUTH_API_BASE_URL } from '$lib/server/config';
import { proxyJson } from '$lib/server/proxy';
import type { RequestHandler } from './$types';

export const GET: RequestHandler = async (event) =>
	proxyJson(event, `${AUTH_API_BASE_URL}/auth/verify`, 'GET');
