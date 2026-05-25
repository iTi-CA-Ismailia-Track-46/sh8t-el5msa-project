import type { components } from '$lib/types/generated';
import { createApiClient } from './client';
import { ApiError } from './error';

export const getApps = async (token: string): Promise<components['schemas']['AppDto'][]> => {
	const client = createApiClient(token);
	const { data, error, response } = await client.GET('/apps');
	if (error) throw new ApiError(response.status, error as any);
	return data || [];
};

export const createApp = async (
	token: string,
	payload: {
		appName: string;
		repoUrl: string;
		branch: string;
		appType: 'SERVER' | 'STATIC';
		rootDirectory: string;
		dockerfilePath?: string;
		port?: number;
		buildCommand?: string;
		outputDir?: string;
		envVars: { name: string; value: string }[];
	}
): Promise<components['schemas']['AppCreatedDto']> => {
	const client = createApiClient(token);

	const appConfig =
		payload.appType === 'SERVER'
			? ({
					port: payload.port ?? 3000,
					dockerfilePath: payload.dockerfilePath ?? 'Dockerfile'
				} as const)
			: ({
					buildCommand: payload.buildCommand ?? '',
					outputDir: payload.outputDir ?? 'dist'
				} as const);

	const createAppDto: components['schemas']['CreateAppDto'] = {
		appName: payload.appName,
		repoUrl: payload.repoUrl,
		branch: payload.branch,
		appType: payload.appType,
		rootDirectory: payload.rootDirectory,
		envVars: payload.envVars,
		appConfig
	};
	const { data, error, response } = await client.POST('/apps', {
		body: createAppDto
	});
	if (error) throw new ApiError(response.status, error as any);
	return data as NonNullable<typeof data>;
};

export const getAppDetails = async (
	token: string,
	appId: string
): Promise<components['schemas']['AppDetailsDto']> => {
	const client = createApiClient(token);
	const { data, error, response } = await client.GET('/apps/{appId}', {
		params: { path: { appId: parseInt(appId) } }
	});
	if (error) throw new ApiError(response.status, error as any);
	return data as NonNullable<typeof data>;
};

export const redeployApp = async (
	token: string,
	appId: string
): Promise<components['schemas']['DeploymentDto']> => {
	const client = createApiClient(token);
	const { data, error, response } = await client.POST('/apps/{appId}/deployments', {
		params: { path: { appId: parseInt(appId) } }
	});
	if (error) throw new ApiError(response.status, error as any);
	return data as NonNullable<typeof data>;
};

export const deleteApp = async (token: string, appId: string): Promise<void> => {
	const client = createApiClient(token);
	const { error, response } = await client.DELETE('/apps/{appId}', {
		params: { path: { appId: parseInt(appId) } }
	});
	if (error) throw new ApiError(response.status, error as any);
};

export const updateApp = async (
	token: string,
	appId: string,
	payload: components['schemas']['UpdateAppDto']
): Promise<components['schemas']['AppDto']> => {
	const client = createApiClient(token);
	const { data, error, response } = await client.PATCH('/apps/{appId}', {
		params: { path: { appId: parseInt(appId) } },
		body: payload
	});
	if (error) throw new ApiError(response.status, error as any);
	return data as NonNullable<typeof data>;
};

export const getAppEnvVars = async (
	token: string,
	appId: string
): Promise<components['schemas']['EnvVarDto'][]> => {
	const client = createApiClient(token);
	const { data, error, response } = await client.GET('/apps/{appId}/env', {
		params: { path: { appId: parseInt(appId) } }
	});
	if (error) throw new ApiError(response.status, error as any);
	return data || [];
};

export const setAppEnvVar = async (
	token: string,
	appId: string,
	payload: { name: string; value: string }
): Promise<void> => {
	const client = createApiClient(token);
	const { error, response } = await client.PUT('/apps/{appId}/env', {
		params: { path: { appId: parseInt(appId) } },
		body: payload
	});
	if (error) throw new ApiError(response.status, error as any);
};

export const deleteAppEnvVar = async (token: string, appId: string, key: string): Promise<void> => {
	const client = createApiClient(token);
	const { error, response } = await client.DELETE('/apps/{appId}/env/{key}', {
		params: { path: { appId: parseInt(appId), key } }
	});
	if (error) throw new ApiError(response.status, error as any);
};
export const getAppDeployments = async (
	token: string,
	appId: string,
	page: number = 0,
	size: number = 10
) => {
	const client = createApiClient(token);
	const { data, error, response } = await client.GET('/apps/{appId}/deployments', {
		params: {
			path: { appId: parseInt(appId) },
			// OpenAPI client does not support deeply nested objects
			// and pagination works fine this way anyway
			query: { page, size, sort: 'createdAt,desc' } as any
		}
	});
	if (error) throw new ApiError(response.status, error as any);
	return data as NonNullable<typeof data>;
};

export const getAppLogs = async (
	token: string,
	appId: string,
	tail: number = 100,
	sinceSeconds: number = 3600
): Promise<string[]> => {
	const client = createApiClient(token);
	const { data, error, response } = await client.GET('/apps/{appId}/logs', {
		params: {
			path: { appId: parseInt(appId) },
			query: { tail, sinceSeconds }
		}
	});

	if (error) throw new ApiError(response.status, error as any);
	if (!data) return [];

	return data;
};

export const getAppLogsStreamUrl = (appId: string): string => {
	return `/api/apps/${appId}/logs/stream`;
};

export const getDeploymentLogs = async (
	token: string,
	appId: string,
	deploymentId: string
): Promise<string[]> => {
	const client = createApiClient(token);
	const { data, error, response } = await client.GET(
		'/apps/{appId}/deployments/{deploymentId}/logs',
		{
			params: {
				path: { appId: parseInt(appId), deploymentId: parseInt(deploymentId) }
			}
		}
	);

	if (error) throw new ApiError(response.status, error as any);
	return data || [];
};

export const getLatestDeployment = async (
	token: string,
	appId: string
): Promise<components['schemas']['DeploymentDto']> => {
	const client = createApiClient(token);
	const { data, error, response } = await client.GET('/apps/{appId}/deployments/latest', {
		params: { path: { appId: parseInt(appId) } }
	});
	if (error) throw new ApiError(response.status, error as any);
	return data as NonNullable<typeof data>;
};

export const rollbackDeployment = async (
	token: string,
	appId: string,
	deploymentId: string
): Promise<components['schemas']['DeploymentDto']> => {
	const client = createApiClient(token);
	const { data, error } = await client.PATCH('/apps/{appId}/deployments/{deploymentId}/rollback', {
		params: {
			path: { appId: parseInt(appId), deploymentId: parseInt(deploymentId) }
		}
	});

	if (error) throw error;
	return data;
};

export const getDeploymentLogsStreamUrl = (appId: string, deploymentId: string): string => {
	return `/api/apps/${appId}/deployments/${deploymentId}/logs/stream`;
};
