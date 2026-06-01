import type { PageServerLoad } from './$types';
import { redirect } from '@sveltejs/kit';
import { getAppDeployments, getAppDetails } from '$lib/api/apps';
import { ApiError } from '$lib/api/error';
import { clearAuthCookies } from '$lib/auth/cookies';
import { requireAuth } from '$lib/auth/guards';

export const load: PageServerLoad = async (event) => {
	requireAuth(event);
	const appId = event.params.id;
	let page = Number(event.url.searchParams.get('page')) || 1;
	if (page < 1) {
		page = 1;
	}

	try {
		const [{ details }, deploymentsPage] = await Promise.all([
			event.parent(),
			getAppDeployments(event.locals.api, appId, page - 1)
		]);

		return { appDetails: details, deploymentsPage, pageNumber: page };
	} catch (err) {
		if (err instanceof ApiError && err.status === 401) {
			clearAuthCookies(event.cookies);
			throw redirect(302, '/login');
		}
		throw err;
	}
};
