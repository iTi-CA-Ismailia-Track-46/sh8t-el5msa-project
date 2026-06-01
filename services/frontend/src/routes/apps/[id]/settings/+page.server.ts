import type { PageServerLoad } from './$types';
import { redirect } from '@sveltejs/kit';
import { getAppEnvVars } from '$lib/api/apps';
import { ApiError } from '$lib/api/error';
import { clearAuthCookies } from '$lib/auth/cookies';
import { requireAuth } from '$lib/auth/guards';

export const load: PageServerLoad = async (event) => {
	const token = requireAuth(event);
	const appId = event.params.id;
	try {
		const envVars = await getAppEnvVars(event.locals.api, appId);
		return { envVars };
	} catch (err) {
		if (err instanceof ApiError && err.status === 401) {
			clearAuthCookies(event.cookies);
			throw redirect(302, '/login');
		}
		throw err;
	}
};
