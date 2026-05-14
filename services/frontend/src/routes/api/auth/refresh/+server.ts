import { AUTH_API_BASE_URL } from '$lib/server/config';
import { proxyJson } from '$lib/server/proxy';
import type { RequestHandler } from './$types';

export const POST: RequestHandler = async ({ request }) =>
	proxyJson(request, `${AUTH_API_BASE_URL}/auth/refresh`, 'POST');
