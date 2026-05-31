import type { PageServerLoad } from './$types';
import { redirect } from '@sveltejs/kit';
import { requireAuth } from '$lib/auth/guards';
import { getRepositories } from '$lib/api/github';
import { ApiError } from '$lib/api/error';
import type { ApiProblemDetail } from '$lib/types/api';
import { clearAuthCookies } from '$lib/auth/cookies';

export const load: PageServerLoad = async (event) => {
	const token = requireAuth(event);

	try {
		const repos = await getRepositories(event.locals.api);
		return { repos, installationUrl: null };
	} catch (err) {
		if (err instanceof ApiError && err.status === 401) {
			clearAuthCookies(event.cookies);
			throw redirect(302, '/login');
		}
		if (err instanceof ApiError) {
			const detail = err.detail as ApiProblemDetail;
			if (detail?.installationUrl) {
				return { repos: [], installationUrl: detail.installationUrl };
			}
		}
		return { repos: [], installationUrl: null };
	}
};
