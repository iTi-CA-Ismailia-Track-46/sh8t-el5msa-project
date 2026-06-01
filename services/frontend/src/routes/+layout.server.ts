import type { LayoutServerLoad } from './$types';
import { verifyToken } from '$lib/api/auth';
import { clearAuthCookies } from '$lib/auth/cookies';
import { writeLog } from '$lib/server/logger';

export const load: LayoutServerLoad = async ({ locals, cookies, fetch }) => {
	if (!locals.token) {
		return { user: null };
	}

	try {
		const response = await verifyToken(locals.token, fetch);
		return { user: response.data };
	} catch (err) {
		writeLog('error', {
			message: 'Failed to verify token in layout',
			error: err instanceof Error ? err.message : String(err)
		});
		clearAuthCookies(cookies);
		return { user: null };
	}
};
