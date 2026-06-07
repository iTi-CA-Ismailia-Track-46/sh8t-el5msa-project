import type { PageServerLoad } from './$types';
import { redirect } from '@sveltejs/kit';
import { getAppDeployments, getAppDetails } from '$lib/api/apps';
import { ApiError } from '$lib/api/error';
import { clearAuthCookies } from '$lib/auth/cookies';
import { requireAuth } from '$lib/auth/guards';
import { writeLog } from '$lib/server/logger';

export const load: PageServerLoad = async (event) => {
	requireAuth(event);
	const appId = event.params.id;
	let page = Number(event.url.searchParams.get('page')) || 1;
	if (page < 1) {
		page = 1;
	}

	writeLog('info', {
		message: 'Loading app deployments',
		appId,
		page,
		pathname: event.url.pathname
	});

	try {
		const [{ details }, deploymentsPage] = await Promise.all([
			event.parent(),
			getAppDeployments(event.locals.api, appId, page - 1)
		]);

		writeLog('info', {
			message: 'Successfully loaded deployments',
			appId,
			appName: details?.app.appName,
			deploymentsCount: deploymentsPage?.content?.length,
			totalPages: deploymentsPage?.totalPages
		});

		return { appDetails: details, deploymentsPage, pageNumber: page };
	} catch (err) {
		writeLog('error', {
			message: 'Error loading app deployments',
			appId,
			error: err instanceof Error ? err.message : String(err),
			status: err instanceof ApiError ? err.status : undefined,
			detail: err instanceof ApiError ? JSON.stringify(err.detail) : undefined
		});

		if (err instanceof ApiError && err.status === 401) {
			clearAuthCookies(event.cookies);
			throw redirect(302, '/login');
		}
		throw err;
	}
};
