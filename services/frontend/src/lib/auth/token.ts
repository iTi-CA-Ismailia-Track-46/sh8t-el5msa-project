const ACCESS_TOKEN_KEY = 'sh8t_el5msa_access_token';
const REFRESH_TOKEN_KEY = 'sh8t_el5msa_refresh_token';

export const getAccessToken = (): string | null => {
	if (typeof window === 'undefined') {
		return null;
	}

	return window.localStorage.getItem(ACCESS_TOKEN_KEY);
};

export const setAccessToken = (token: string): void => {
	if (typeof window === 'undefined') {
		return;
	}

	window.localStorage.setItem(ACCESS_TOKEN_KEY, token);
};

export const getRefreshToken = (): string | null => {
	if (typeof window === 'undefined') {
		return null;
	}

	return window.localStorage.getItem(REFRESH_TOKEN_KEY);
};

export const setRefreshToken = (token: string): void => {
	if (typeof window === 'undefined') {
		return;
	}

	window.localStorage.setItem(REFRESH_TOKEN_KEY, token);
};

export const setTokenPair = (accessToken: string, refreshToken: string): void => {
	setAccessToken(accessToken);
	setRefreshToken(refreshToken);
};

export const clearAccessToken = (): void => {
	if (typeof window === 'undefined') {
		return;
	}

	window.localStorage.removeItem(ACCESS_TOKEN_KEY);
	window.localStorage.removeItem(REFRESH_TOKEN_KEY);
};
