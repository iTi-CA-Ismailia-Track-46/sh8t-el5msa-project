export interface ApiProblemDetail {
	title?: string;
	status?: number;
	detail?: string;
	path?: string;
	fieldErrors?: Record<string, string>;
	installationUrl?: string;
	correlationId?: string;
}

export interface AuthApiResponse<T> {
	status_code: number;
	message: string;
	data: T;
}

export interface LoginRequest {
	userName: string;
	password: string;
}

export interface TokenPair {
	refreshToken: string;
	refreshTokenExpireTime: string;
	accessToken: string;
	accessTokenExpireTime: string;
}

export interface UserJwtDTO {
	userName: string;
}
