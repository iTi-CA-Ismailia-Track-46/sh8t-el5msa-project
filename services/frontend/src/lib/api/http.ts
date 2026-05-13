import { ApiError } from './error';

const defaultError = { message: 'Request failed' };

const isJsonContentType = (contentType: string | null): boolean =>
	Boolean(contentType?.includes('application/json'));

export const requestJson = async <T>(
	path: string,
	options: RequestInit = {},
	token?: string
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

	const contentType = response.headers.get('content-type');
	const body = isJsonContentType(contentType) ? await response.json() : await response.text();

	if (!response.ok) {
		throw new ApiError(
			response.status,
			typeof body === 'object' && body !== null ? body : defaultError
		);
	}

	return body as T;
};
