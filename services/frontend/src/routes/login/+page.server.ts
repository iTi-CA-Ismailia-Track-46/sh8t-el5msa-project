import { fail, redirect } from '@sveltejs/kit';
import type { Actions, PageServerLoad } from './$types';
import { login } from '$lib/api/auth';
import { ApiError } from '$lib/api/error';
import { setAuthCookies, clearAuthCookies } from '$lib/auth/cookies';
import { redirectIfAuthenticated } from '$lib/auth/guards';
import { writeLog } from '$lib/server/logger';
import { getOrCreateUser } from '$lib/api/user';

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
			event.locals.token = response.data.accessToken;
			writeLog('info', { message: 'Login successful, cookies set', userName });
			try {
				await getOrCreateUser(event.locals.api);
				writeLog('info', { message: 'User checked/created successfully', userName });
			} catch (err) {
				if (err instanceof ApiError) {
					writeLog('error', {
						message: 'Failed to check/create user after login',
						userName,
						status: err.status,
						detail: JSON.stringify(err.detail)
					});
				} else {
					writeLog('error', {
						message: 'Unexpected error during user check/creation after login',
						userName,
						error: err instanceof Error ? err.message : String(err),
						stack: err instanceof Error ? err.stack : undefined
					});
				}
				// Clear the cookies that were just set, as the login process is not complete.
				clearAuthCookies(event.cookies);
				return fail(500, {
					message: 'An error occurred while finalizing your login. Please try again.'
				});
			}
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
