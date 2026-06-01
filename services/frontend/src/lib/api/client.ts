import createClient from 'openapi-fetch';
import type { paths } from '$lib/types/generated';

export const createApiClient = (fetchFn: typeof fetch, baseUrl: string = '/api') => {
	return createClient<paths>({
		baseUrl,
		fetch: fetchFn
	});
};
