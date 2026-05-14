import { env } from '$env/dynamic/public';

const normalize = (value: string): string => value.replace(/\/+$/, '');

export const AUTH_API_BASE_URL = normalize(
	env.PUBLIC_AUTH_API_BASE_URL || 'http://localhost:8000/api/v1'
);
export const CRUD_API_BASE_URL = normalize(env.PUBLIC_CRUD_API_BASE_URL || 'http://localhost:8080');
