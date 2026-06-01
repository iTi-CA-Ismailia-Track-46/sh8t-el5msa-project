import { ApiError } from './error';
const defaultError = { message: 'Request failed' };

const isJsonContentType = (contentType: string | null): boolean =>
	Boolean(contentType?.includes('application/json'));

const parseResponseBody = async (response: Response): Promise<unknown> => {
	const contentType = response.headers.get('content-type');
	return isJsonContentType(contentType) ? await response.json() : await response.text();
};

export const requestJson = async <T>(
	path: string,
	options: RequestInit & { fetch?: typeof fetch } = {},
	token?: string
): Promise<T> => {
	const headers = new Headers(options.headers);

	if (!headers.has('Content-Type') && options.body) {
		headers.set('Content-Type', 'application/json');
	}

	if (token) {
		headers.set('Authorization', `Bearer ${token}`);
	}

	const fetchFn = options.fetch || fetch;

	const response = await fetchFn(path, {
		...options,
		headers
	});

	const body = await parseResponseBody(response);

	if (!response.ok) {
		throw new ApiError(
			response.status,
			typeof body === 'object' && body !== null ? body : defaultError
		);
	}

	return body as T;
};
