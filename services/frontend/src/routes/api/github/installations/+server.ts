import { CRUD_API_BASE_URL } from '$lib/server/config';
import { proxyJson } from '$lib/server/proxy';
import type { RequestHandler } from './$types';

export const GET: RequestHandler = async ({ request }) =>
	proxyJson(request, `${CRUD_API_BASE_URL}/github/installations`, 'GET');

export const POST: RequestHandler = async ({ request }) =>
	proxyJson(request, `${CRUD_API_BASE_URL}/github/installations`, 'POST');

export const DELETE: RequestHandler = async ({ request }) =>
	proxyJson(request, `${CRUD_API_BASE_URL}/github/installations`, 'DELETE');
