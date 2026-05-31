import type { PageServerLoad } from './$types';
import { redirect } from '@sveltejs/kit';
import { requireAuth } from '$lib/auth/guards';
import { getInstallation, getRepositories } from '$lib/api/github';
import { ApiError } from '$lib/api/error';
import type { ApiProblemDetail } from '$lib/types/api';
import { clearAuthCookies } from '$lib/auth/cookies';

export const load: PageServerLoad = async (event) => {
	const token = requireAuth(event);

	let installation = null;
	let installationUrl: string | null = null;

	try {
		installation = await getInstallation(event.locals.api);
		if (!installation?.installationId) {
			await getRepositories(event.locals.api);
		}
	} catch (err) {
		if (err instanceof ApiError) {
			if (err.status === 401) {
				clearAuthCookies(event.cookies);
				throw redirect(302, '/login');
			}
			const detail = err.detail as ApiProblemDetail;
			if (detail?.installationUrl) {
				installationUrl = detail.installationUrl;
			}
		}
	}

	return { installation, installationUrl };
};
