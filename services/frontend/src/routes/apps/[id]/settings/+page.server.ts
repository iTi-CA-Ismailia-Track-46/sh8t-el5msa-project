import type { PageServerLoad } from './$types';
import { redirect } from '@sveltejs/kit';
import { getAppEnvVars } from '$lib/api/apps';
import { getAppDatabases, getDatabases } from '$lib/api/databases';
import { ApiError } from '$lib/api/error';
import { clearAuthCookies } from '$lib/auth/cookies';
import { requireAuth } from '$lib/auth/guards';
import { writeLog } from '$lib/server/logger';

export const load: PageServerLoad = async (event) => {
	const token = requireAuth(event);
	const appId = event.params.id;
	writeLog('info', { message: 'Loading app settings', appId, pathname: event.url.pathname });
	try {
		const [envVars, appDatabases, databases] = await Promise.all([
			getAppEnvVars(event.locals.api, appId),
			getAppDatabases(event.locals.api, appId),
			getDatabases(event.locals.api)
		]);
		writeLog('info', {
			message: 'Successfully loaded app settings data',
			appId,
			envVarsCount: envVars?.length,
			appDatabasesCount: appDatabases?.length,
			totalDatabasesCount: databases?.length
		});
		return { envVars, appDatabases, databases };
	} catch (err) {
		writeLog('error', {
			message: 'Error loading app settings',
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
