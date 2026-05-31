import { redirect } from '@sveltejs/kit';
import type { RequestEvent } from '@sveltejs/kit';

export const requireAuth = (event: RequestEvent): string => {
	const token = event.locals.token;
	if (!token) {
		throw redirect(302, '/login');
	}
	return token;
};

export const redirectIfAuthenticated = (event: RequestEvent): void => {
	if (event.locals.token) {
		throw redirect(302, '/apps');
	}
};
