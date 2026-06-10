import type { paths } from '$lib/types/generated';
import type { Client } from 'openapi-fetch';
import { ApiError } from './error';

export const getOrCreateUser = async (api: Client<paths>): Promise<void> => {
	const { error, response } = await api.POST('/users');
	const status = response.status;

	if (error || status != 200)
		throw new ApiError(status, error || { message: "Couldn't create or get user" });
};
