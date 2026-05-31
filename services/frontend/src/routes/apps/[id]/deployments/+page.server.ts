import type { PageServerLoad } from './$types';
import { redirect } from '@sveltejs/kit';
import { getAppDeployments, getAppDetails } from '$lib/api/apps';
import { ApiError } from '$lib/api/error';
import { clearAuthCookies } from '$lib/auth/cookies';
import { requireAuth } from '$lib/auth/guards';

export const load: PageServerLoad = async (event) => {
	requireAuth(event);
	const appId = event.params.id;

	try {
		const [{ details }, deploymentsPage] = await Promise.all([
			event.parent(),
			getAppDeployments(event.locals.api, appId, 0)
		]);

		return { appDetails: details, deploymentsPage, pageNumber: 0 };
	} catch (err) {
		if (err instanceof ApiError && err.status === 401) {
			clearAuthCookies(event.cookies);
			throw redirect(302, '/login');
		}
		throw err;
	}
};
