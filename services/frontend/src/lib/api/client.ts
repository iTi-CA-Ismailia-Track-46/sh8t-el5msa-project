import createClient from 'openapi-fetch';
import type { paths } from '$lib/types/generated';
import { clearAccessToken, getRefreshToken, setTokenPair } from '$lib/auth/token';
import type { AuthApiResponse, TokenPair } from '$lib/types/api';

const createFetchWithTokenRefresh = (token?: string) => {
	return async (request: Request): Promise<Response> => {
		if (token && !request.headers.has('Authorization')) {
			request.headers.set('Authorization', `Bearer ${token}`);
		}

		let response = await fetch(request);

		if (response.status === 401 && token) {
			const refreshToken = getRefreshToken();
			if (refreshToken) {
				const refreshResponse = await fetch('/api/auth/refresh', {
					method: 'POST',
					headers: { 'Content-Type': 'application/json' },
					body: JSON.stringify({ refreshToken }),
					credentials: 'same-origin'
				});

				if (refreshResponse.ok) {
					const data = (await refreshResponse.json()) as AuthApiResponse<TokenPair>;
					if (data.data?.accessToken && data.data?.refreshToken) {
						setTokenPair(data.data.accessToken, data.data.refreshToken);
						request.headers.set('Authorization', `Bearer ${data.data.accessToken}`);
						response = await fetch(request);
					}
				} else {
					clearAccessToken();
				}
			}
		}

		return response;
	};
};

export const createApiClient = (token?: string) => {
	return createClient<paths>({
		baseUrl: '/api',
		fetch: createFetchWithTokenRefresh(token)
	});
};
