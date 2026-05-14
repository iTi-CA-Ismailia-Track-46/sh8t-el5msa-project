import { CRUD_API_BASE_URL } from '$lib/server/config';
import { proxyJson } from '$lib/server/proxy';
import type { RequestHandler } from './$types';

export const GET: RequestHandler = async ({ request, params }) =>
	proxyJson(request, `${CRUD_API_BASE_URL}/apps/${params.id}/env`, 'GET');

export const PUT: RequestHandler = async ({ request, params }) =>
	proxyJson(request, `${CRUD_API_BASE_URL}/apps/${params.id}/env`, 'PUT');
