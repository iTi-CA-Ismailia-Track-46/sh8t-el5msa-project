import type { PageServerLoad } from './$types';
import { redirect } from '@sveltejs/kit';
import { getApps } from '$lib/api/apps';
import { ApiError } from '$lib/api/error';
import { clearAuthCookies } from '$lib/auth/cookies';
import { requireAuth } from '$lib/auth/guards';
import { writeLog } from '$lib/server/logger';

export const load: PageServerLoad = async (event) => {
	requireAuth(event);

	writeLog('info', { message: 'Loading apps...', pathname: event.url.pathname });

	try {
		const apps = await getApps(event.locals.api);
		writeLog('info', { message: 'Successfully loaded apps', count: apps?.length });
		return { apps };
	} catch (err) {
		writeLog('error', {
			message: 'Error loading apps',
			error: err instanceof Error ? err.message : String(err),
			status: err instanceof ApiError ? err.status : undefined
		});

		if (err instanceof ApiError && err.status === 401) {
			clearAuthCookies(event.cookies);
			throw redirect(302, '/login');
		}
		const message = err instanceof ApiError ? err.message : 'Failed to load apps';
		return { apps: [], loadFailed: true, errorMessage: message };
	}
};
