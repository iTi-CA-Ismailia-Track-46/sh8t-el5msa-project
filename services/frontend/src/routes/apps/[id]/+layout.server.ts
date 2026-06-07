import type { LayoutServerLoad } from './$types';
import { error, redirect } from '@sveltejs/kit';
import { getAppDetails } from '$lib/api/apps';
import { ApiError } from '$lib/api/error';
import { clearAuthCookies } from '$lib/auth/cookies';
import { requireAuth } from '$lib/auth/guards';

export const load: LayoutServerLoad = async (event) => {
	requireAuth(event);
	const appId = event.params.id;

	if (!appId) {
		error(404, 'App ID missing');
	}

	try {
		const details = await getAppDetails(event.locals.api, appId);
		if (!details) {
			error(404, 'App not found');
		}
		return { details };
	} catch (err) {
		if (err instanceof ApiError && err.status === 401) {
			clearAuthCookies(event.cookies);
			throw redirect(302, '/login');
		}

		if (err instanceof ApiError && err.status === 404) {
			error(404, 'App not found');
		}

		throw err;
	}
};
