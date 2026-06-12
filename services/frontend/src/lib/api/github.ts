import type { components, paths } from '$lib/types/generated';
import type { Client } from 'openapi-fetch';
import { ApiError } from './error';

export type Repository =
	components['schemas']['InternalGithubRepositoriesGet200ResponseRepositoriesInner'];
export type GetInstallationDto = components['schemas']['GetInstallationDto'];

export const addInstallationToUser = async (
	api: Client<paths>,
	installationId: string
): Promise<void> => {
	const { error, response } = await api.POST('/github/installations', {
		body: {
			installationId
		}
	});

	const status = response.status;
	if (error) throw new ApiError(status, error);
};

export const getRepositories = async (api: Client<paths>): Promise<Repository[]> => {
	const { data, error, response } = await api.GET('/github/repositories');
	const status = response.status;

	if (error) throw new ApiError(status, error);
	return data || [];
};

export const getInstallation = async (api: Client<paths>): Promise<GetInstallationDto | null> => {
	const { data, error, response } = await api.GET('/github/installations');
	const status = response.status;
	if (error) throw new ApiError(status, error);
	return data ?? null;
};

export const removeInstallationFromUser = async (api: Client<paths>): Promise<void> => {
	const { error, response } = await api.DELETE('/github/installations');
	const status = response.status;
	if (error) throw new ApiError(status, error);
};
