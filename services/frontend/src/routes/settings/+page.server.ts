import type { PageServerLoad } from './$types';
import { redirect } from '@sveltejs/kit';
import { requireAuth } from '$lib/auth/guards';
import { getInstallation, getRepositories } from '$lib/api/github';
import { ApiError } from '$lib/api/error';
import type { ApiProblemDetail } from '$lib/types/api';
import { clearAuthCookies } from '$lib/auth/cookies';
import { writeLog } from '$lib/server/logger';

export const load: PageServerLoad = async (event) => {
	const token = requireAuth(event);
	writeLog('info', { message: 'Loading settings', pathname: event.url.pathname });

	let installation = null;
	let installationUrl: string | null = null;

	try {
		installation = await getInstallation(event.locals.api);
		writeLog('info', {
			message: 'Loaded GitHub installation',
			hasInstallation: !!installation?.installationId
		});
		if (!installation?.installationId) {
			await getRepositories(event.locals.api);
		}
	} catch (err) {
		writeLog('error', {
			message: 'Error loading settings data',
			error: err instanceof Error ? err.message : String(err),
			status: err instanceof ApiError ? err.status : undefined,
			detail: err instanceof ApiError ? JSON.stringify(err.detail) : undefined
		});

		if (err instanceof ApiError) {
			if (err.status === 401) {
				clearAuthCookies(event.cookies);
				throw redirect(302, '/login');
			}
			const detail = err.detail as ApiProblemDetail;
			if (detail?.installationUrl) {
				installationUrl = detail.installationUrl;
				writeLog('info', {
					message: 'GitHub installation URL found in error detail',
					installationUrl
				});
			}
		}
	}

	return { installation, installationUrl };
};
