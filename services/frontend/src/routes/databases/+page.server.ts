import type { PageServerLoad } from './$types';
import { redirect } from '@sveltejs/kit';
import { getDatabases } from '$lib/api/databases';
import { ApiError } from '$lib/api/error';
import { clearAuthCookies } from '$lib/auth/cookies';
import { requireAuth } from '$lib/auth/guards';
import { writeLog } from '$lib/server/logger';

export const load: PageServerLoad = async (event) => {
	requireAuth(event);

	writeLog('info', { message: 'Loading databases...', pathname: event.url.pathname });

	try {
		const databases = await getDatabases(event.locals.api);
		writeLog('info', { message: 'Successfully loaded databases', count: databases?.length });
		return { databases };
	} catch (err) {
		writeLog('error', {
			message: 'Error loading databases',
			error: err instanceof Error ? err.message : String(err),
			status: err instanceof ApiError ? err.status : undefined
		});

		if (err instanceof ApiError && err.status === 401) {
			clearAuthCookies(event.cookies);
			throw redirect(302, '/login');
		}
		const message = err instanceof ApiError ? err.message : 'Failed to load databases';
		return { databases: [], loadFailed: true, errorMessage: message };
	}
};
