import type { components, paths } from '$lib/types/generated';
import type { Client } from 'openapi-fetch';
import type { ApiProblemDetail } from '$lib/types/api';
import { ApiError } from './error';

export const getDatabases = async (
	api: Client<paths>
): Promise<components['schemas']['DatabaseListItemDto'][]> => {
	const result = await api.GET('/databases');
	const error = (result as { error?: ApiProblemDetail; response?: Response }).error;
	if (error) {
		const response = (result as { response?: Response }).response;
		throw new ApiError(response?.status ?? 500, error);
	}
	return result.data || [];
};

export const createDatabase = async (
	api: Client<paths>,
	payload: components['schemas']['CreateDatabaseDto']
): Promise<components['schemas']['DatabaseDto']> => {
	const result = await api.POST('/databases', {
		body: payload
	});
	const error = (result as { error?: ApiProblemDetail; response?: Response }).error;
	if (error) {
		const response = (result as { response?: Response }).response;
		throw new ApiError(response?.status ?? 500, error);
	}
	return result.data as NonNullable<typeof result.data>;
};

export const deleteDatabase = async (api: Client<paths>, id: number): Promise<void> => {
	const result = await api.DELETE('/databases/{id}', {
		params: { path: { id } }
	});
	const error = (result as { error?: ApiProblemDetail; response?: Response }).error;
	if (error) {
		const response = (result as { response?: Response }).response;
		throw new ApiError(response?.status ?? 500, error);
	}
};

export const getAppDatabases = async (
	api: Client<paths>,
	appId: string
): Promise<components['schemas']['GetAppDatabasesDto'][]> => {
	const result = await api.GET('/apps/{appId}/databases', {
		params: { path: { appId: parseInt(appId) } }
	});
	const error = (result as { error?: ApiProblemDetail; response?: Response }).error;
	if (error) {
		const response = (result as { response?: Response }).response;
		throw new ApiError(response?.status ?? 500, error);
	}
	return result.data || [];
};

export const connectAppDatabase = async (
	api: Client<paths>,
	appId: string,
	dbId: number,
	alias: string
): Promise<void> => {
	const result = await api.POST('/apps/{appId}/databases/{dbId}', {
		params: { path: { appId: parseInt(appId), dbId } },
		body: { alias }
	});
	const error = (result as { error?: ApiProblemDetail; response?: Response }).error;
	if (error) {
		const response = (result as { response?: Response }).response;
		throw new ApiError(response?.status ?? 500, error);
	}
};

export const disconnectAppDatabase = async (
	api: Client<paths>,
	appId: string,
	dbId: number
): Promise<void> => {
	const result = await api.DELETE('/apps/{appId}/databases/{dbId}', {
		params: { path: { appId: parseInt(appId), dbId } }
	});
	const error = (result as { error?: ApiProblemDetail; response?: Response }).error;
	if (error) {
		const response = (result as { response?: Response }).response;
		throw new ApiError(response?.status ?? 500, error);
	}
};
