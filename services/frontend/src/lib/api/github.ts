import type { components } from '$lib/types/generated';
import { createApiClient } from './client';
import { ApiError } from './error';

export type Repository = components['schemas']['GetRepositoriesItemDto'];

export const addInstallationToUser = async (
	token: string,
	installationId: string
): Promise<void> => {
	const client = createApiClient(token);
	const { error, response } = await client.POST('/github/installations', {
		body: {
			installationId
		}
	});

	const status = response.status;
	if (error) throw new ApiError(status, error);
};

export const getRepositories = async (token: string, owner: string): Promise<Repository[]> => {
	const client = createApiClient(token);
	const { data, error, response } = await client.GET('/github/repositories');
	const status = response.status;

	if (error) throw new ApiError(status, error);
	return data || [];
};
