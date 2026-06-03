import { dev } from '$app/environment';
import type { Cookies } from '@sveltejs/kit';
import type { TokenPair } from '$lib/types/api';

export const ACCESS_COOKIE = 'access_token';
export const REFRESH_COOKIE = 'refresh_token';

const cookieOptions = {
	httpOnly: true,
	secure: !dev,
	sameSite: 'lax' as const,
	path: '/'
};

export const setAuthCookies = (cookies: Cookies, tokenPair: TokenPair): void => {
	cookies.set(ACCESS_COOKIE, tokenPair.accessToken, cookieOptions);
	cookies.set(REFRESH_COOKIE, tokenPair.refreshToken, cookieOptions);
};

export const clearAuthCookies = (cookies: Cookies): void => {
	cookies.delete(ACCESS_COOKIE, { path: '/' });
	cookies.delete(REFRESH_COOKIE, { path: '/' });
};
