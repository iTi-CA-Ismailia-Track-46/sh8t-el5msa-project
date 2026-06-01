import type { RequestHandler } from './$types';
import { clearAuthCookies } from '$lib/auth/cookies';

export const POST: RequestHandler = async ({ cookies }) => {
	clearAuthCookies(cookies);
	return new Response(null, { status: 204 });
};
