import { redirect } from '@sveltejs/kit';
import type { PageServerLoad } from './$types';
import { addInstallationToUser } from '$lib/api/github';
import { requireAuth } from '$lib/auth/guards';
import { writeLog } from '$lib/server/logger';
import { ApiError } from '$lib/api/error';

export const load: PageServerLoad = async (event) => {
	const installationId = event.url.searchParams.get('installation_id');
	writeLog('info', {
		message: 'GitHub callback received',
		installationId,
		pathname: event.url.pathname
	});
	requireAuth(event);

	if (!installationId) {
		writeLog('warn', { message: 'GitHub callback missing installation_id' });
		throw redirect(302, '/apps');
	}

	try {
		await addInstallationToUser(event.locals.api, installationId);
		writeLog('info', { message: 'Successfully registered GitHub installation', installationId });
	} catch (err) {
		writeLog('error', {
			message: 'Failed to register GitHub installation',
			installationId,
			error: err instanceof Error ? err.message : String(err),
			status: err instanceof ApiError ? err.status : undefined,
			detail: err instanceof ApiError ? JSON.stringify(err.detail) : undefined
		});
	}

	throw redirect(302, '/apps/new');
};
