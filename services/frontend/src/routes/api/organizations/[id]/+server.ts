import { CRUD_API_BASE_URL } from '$lib/server/config';
import { proxyJson } from '$lib/server/proxy';
import type { RequestHandler } from './$types';

export const GET: RequestHandler = async (event) =>
	proxyJson(event, `${CRUD_API_BASE_URL}/api/v1/organizations/${event.params.id}`, 'GET');

export const DELETE: RequestHandler = async (event) =>
	proxyJson(event, `${CRUD_API_BASE_URL}/api/v1/organizations/${event.params.id}`, 'DELETE');
