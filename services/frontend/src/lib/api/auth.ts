import type { AuthApiResponse, LoginRequest, TokenPair, UserJwtDTO } from '$lib/types/api';
import { requestJson } from './http';

export const login = (payload: LoginRequest): Promise<AuthApiResponse<TokenPair>> =>
	requestJson<AuthApiResponse<TokenPair>>('/api/auth/login', {
		method: 'POST',
		body: JSON.stringify(payload)
	});

export const verifyToken = (token: string): Promise<AuthApiResponse<UserJwtDTO>> =>
	requestJson<AuthApiResponse<UserJwtDTO>>('/api/auth/verify', { method: 'GET' }, token);
