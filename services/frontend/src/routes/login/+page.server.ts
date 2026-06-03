import { fail, redirect } from '@sveltejs/kit';
import type { Actions, PageServerLoad } from './$types';
import { login } from '$lib/api/auth';
import { ApiError } from '$lib/api/error';
import { setAuthCookies } from '$lib/auth/cookies';
import { redirectIfAuthenticated } from '$lib/auth/guards';
import { writeLog } from '$lib/server/logger';

export const load: PageServerLoad = async (event) => {
	redirectIfAuthenticated(event);
};

export const actions: Actions = {
	default: async (event) => {
		const formData = await event.request.formData();
		const userName = formData.get('userName')?.toString().trim();
		const password = formData.get('password')?.toString();

		if (!userName || !password) {
			return fail(400, { message: 'Username and password are required.' });
		}

		try {
			const response = await login({ userName, password }, event.fetch);
			if (!response?.data?.accessToken || !response?.data?.refreshToken) {
				return fail(500, { message: 'Authentication response was incomplete.' });
			}
			setAuthCookies(event.cookies, response.data);
		} catch (err) {
			if (err instanceof ApiError) {
				return fail(err.status || 400, { message: err.message });
			}
			writeLog('error', {
				message: 'Unexpected error while logging in',
				error: err instanceof Error ? err.message : String(err)
			});
			return fail(500, { message: 'Unexpected error while logging in.' });
		}

		throw redirect(303, '/apps');
	}
};
