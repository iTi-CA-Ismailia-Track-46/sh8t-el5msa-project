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
			writeLog('warn', { message: 'Login attempt with missing credentials', userName });
			return fail(400, { message: 'Username and password are required.' });
		}

		writeLog('info', { message: 'Attempting login', userName });

		try {
			const response = await login({ userName, password }, event.fetch);

			writeLog('info', {
				message: 'Login API response received',
				userName,
				hasAccessToken: !!response?.data?.accessToken,
				hasRefreshToken: !!response?.data?.refreshToken
			});

			if (!response?.data?.accessToken || !response?.data?.refreshToken) {
				writeLog('error', {
					message: 'Authentication response was incomplete',
					userName,
					response: JSON.stringify(response)
				});
				return fail(500, { message: 'Authentication response was incomplete.' });
			}

			setAuthCookies(event.cookies, response.data);
			writeLog('info', { message: 'Login successful, cookies set', userName });
		} catch (err) {
			if (err instanceof ApiError) {
				writeLog('error', {
					message: 'Login failed with ApiError',
					userName,
					status: err.status,
					detail: JSON.stringify(err.detail)
				});
				return fail(err.status || 400, { message: err.message });
			}
			writeLog('error', {
				message: 'Unexpected error while logging in',
				userName,
				error: err instanceof Error ? err.message : String(err),
				stack: err instanceof Error ? err.stack : undefined
			});
			return fail(500, { message: 'Unexpected error while logging in.' });
		}

		throw redirect(303, '/apps');
	}
};
