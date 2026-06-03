import { redirect } from '@sveltejs/kit';
import type { PageServerLoad } from './$types';
import { addInstallationToUser } from '$lib/api/github';
import { requireAuth } from '$lib/auth/guards';
import { writeLog } from '$lib/server/logger';

export const load: PageServerLoad = async (event) => {
	const installationId = event.url.searchParams.get('installation_id');
	const token = requireAuth(event);

	if (!installationId) {
		throw redirect(302, '/apps');
	}

	try {
		await addInstallationToUser(event.locals.api, installationId);
	} catch (err) {
		writeLog('error', {
			message: 'Failed to register GitHub installation',
			error: err instanceof Error ? err.message : String(err)
		});
	}

	throw redirect(302, '/apps/new');
};
