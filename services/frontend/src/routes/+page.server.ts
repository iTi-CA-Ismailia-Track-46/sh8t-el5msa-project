import { redirect } from '@sveltejs/kit';
import type { PageServerLoad } from './$types';
import { writeLog } from '$lib/server/logger';

export const load: PageServerLoad = async ({ locals, url }) => {
	writeLog('info', {
		message: 'Root load triggered',
		pathname: url.pathname,
		authenticated: !!locals.token
	});
	throw redirect(302, locals.token ? '/apps' : '/login');
};
