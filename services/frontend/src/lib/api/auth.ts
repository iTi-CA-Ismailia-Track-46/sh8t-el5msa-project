import type { AuthApiResponse, LoginRequest, TokenPair, UserJwtDTO } from '$lib/types/api';
import { requestJson } from './http';

export const login = (
	payload: LoginRequest,
	customFetch?: typeof fetch
): Promise<AuthApiResponse<TokenPair>> =>
	requestJson<AuthApiResponse<TokenPair>>('/api/auth/login', {
		method: 'POST',
		body: JSON.stringify(payload),
		fetch: customFetch
	});

export const verifyToken = (
	token: string,
	customFetch?: typeof fetch
): Promise<AuthApiResponse<UserJwtDTO>> =>
	requestJson<AuthApiResponse<UserJwtDTO>>(
		'/api/auth/verify',
		{ method: 'GET', fetch: customFetch },
		token
	);
