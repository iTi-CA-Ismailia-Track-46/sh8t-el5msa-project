import { CRUD_API_BASE_URL } from '$lib/server/config';
import { proxyJson } from '$lib/server/proxy';
import type { RequestHandler } from './$types';

export const DELETE: RequestHandler = async (event) =>
	proxyJson(
		event,
		`${CRUD_API_BASE_URL}/api/v1/organizations/${event.params.id}/members/${event.params.userId}`,
		'DELETE'
	);

export const PATCH: RequestHandler = async (event) =>
	proxyJson(
		event,
		`${CRUD_API_BASE_URL}/api/v1/organizations/${event.params.id}/members/${event.params.userId}`,
		'PATCH'
	);
