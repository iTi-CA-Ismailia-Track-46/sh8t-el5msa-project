import { ApiError } from './error';
import { clearAccessToken, getRefreshToken, setTokenPair } from '$lib/auth/token';
import type { AuthApiResponse, TokenPair } from '$lib/types/api';

const defaultError = { message: 'Request failed' };

const isJsonContentType = (contentType: string | null): boolean =>
	Boolean(contentType?.includes('application/json'));

const parseResponseBody = async (response: Response): Promise<unknown> => {
	const contentType = response.headers.get('content-type');
	return isJsonContentType(contentType) ? await response.json() : await response.text();
};

const refreshAccessToken = async (): Promise<string | null> => {
	const refreshToken = getRefreshToken();
	const headers = new Headers();
	let body: string | undefined;

	if (refreshToken) {
		headers.set('Content-Type', 'application/json');
		body = JSON.stringify({ refreshToken });
	}

	const response = await fetch('/api/auth/refresh', {
		method: 'POST',
		headers,
		body,
		credentials: 'same-origin'
	});

	if (!response.ok) {
		clearAccessToken();
		return null;
	}

	const responseBody = (await parseResponseBody(response)) as AuthApiResponse<TokenPair>;
	const tokenPair = responseBody?.data;
	if (!tokenPair?.accessToken || !tokenPair?.refreshToken) {
		clearAccessToken();
		return null;
	}

	setTokenPair(tokenPair.accessToken, tokenPair.refreshToken);
	return tokenPair.accessToken;
};

export const requestJson = async <T>(
	path: string,
	options: RequestInit = {},
	token?: string,
	retried = false
): Promise<T> => {
	const headers = new Headers(options.headers);

	if (!headers.has('Content-Type') && options.body) {
		headers.set('Content-Type', 'application/json');
	}

	if (token) {
		headers.set('Authorization', `Bearer ${token}`);
	}

	const response = await fetch(path, {
		...options,
		headers
	});

	if (response.status === 401 && token && !retried) {
		const refreshedToken = await refreshAccessToken();
		if (refreshedToken) {
			return requestJson<T>(path, options, refreshedToken, true);
		}
	}

	const body = await parseResponseBody(response);

	if (!response.ok) {
		throw new ApiError(
			response.status,
			typeof body === 'object' && body !== null ? body : defaultError
		);
	}

	return body as T;
};
