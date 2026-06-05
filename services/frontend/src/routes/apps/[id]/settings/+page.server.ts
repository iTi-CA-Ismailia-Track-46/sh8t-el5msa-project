import type { PageServerLoad } from './$types';
import { redirect } from '@sveltejs/kit';
import { getAppEnvVars } from '$lib/api/apps';
import { getAppDatabases, getDatabases } from '$lib/api/databases';
import { ApiError } from '$lib/api/error';
import { clearAuthCookies } from '$lib/auth/cookies';
import { requireAuth } from '$lib/auth/guards';

export const load: PageServerLoad = async (event) => {
	const token = requireAuth(event);
	const appId = event.params.id;
	try {
		const [envVars, appDatabases, databases] = await Promise.all([
			getAppEnvVars(event.locals.api, appId),
			getAppDatabases(event.locals.api, appId),
			getDatabases(event.locals.api)
		]);
		return { envVars, appDatabases, databases };
	} catch (err) {
		if (err instanceof ApiError && err.status === 401) {
			clearAuthCookies(event.cookies);
			throw redirect(302, '/login');
		}
		throw err;
	}
};
