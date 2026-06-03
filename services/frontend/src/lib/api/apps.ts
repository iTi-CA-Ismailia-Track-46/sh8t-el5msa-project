import type { components, paths } from '$lib/types/generated';
import type { Client } from 'openapi-fetch';
import { ApiError } from './error';

export const getApps = async (api: Client<paths>): Promise<components['schemas']['AppDto'][]> => {
	const { data, error, response } = await api.GET('/apps');
	if (error) throw new ApiError(response.status, error as any);
	return data || [];
};

export const createApp = async (
	api: Client<paths>,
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
	const { data, error, response } = await api.POST('/apps', {
		body: createAppDto
	});
	if (error) throw new ApiError(response.status, error as any);
	return data as NonNullable<typeof data>;
};

export const getAppDetails = async (
	api: Client<paths>,
	appId: string
): Promise<components['schemas']['AppDetailsDto']> => {
	const { data, error, response } = await api.GET('/apps/{appId}', {
		params: { path: { appId: parseInt(appId) } }
	});
	if (error) throw new ApiError(response.status, error as any);
	return data as NonNullable<typeof data>;
};

export const redeployApp = async (
	api: Client<paths>,
	appId: string
): Promise<components['schemas']['DeploymentDto']> => {
	const { data, error, response } = await api.POST('/apps/{appId}/deployments', {
		params: { path: { appId: parseInt(appId) } }
	});
	if (error) throw new ApiError(response.status, error as any);
	return data as NonNullable<typeof data>;
};

export const deleteApp = async (api: Client<paths>, appId: string): Promise<void> => {
	const { error, response } = await api.DELETE('/apps/{appId}', {
		params: { path: { appId: parseInt(appId) } }
	});
	if (error) throw new ApiError(response.status, error as any);
};

export const updateApp = async (
	api: Client<paths>,
	appId: string,
	payload: components['schemas']['UpdateAppDto']
): Promise<components['schemas']['AppDto']> => {
	const { data, error, response } = await api.PATCH('/apps/{appId}', {
		params: { path: { appId: parseInt(appId) } },
		body: payload
	});
	if (error) throw new ApiError(response.status, error as any);
	return data as NonNullable<typeof data>;
};

export const getAppEnvVars = async (
	api: Client<paths>,
	appId: string
): Promise<components['schemas']['EnvVarDto'][]> => {
	const { data, error, response } = await api.GET('/apps/{appId}/env', {
		params: { path: { appId: parseInt(appId) } }
	});
	if (error) throw new ApiError(response.status, error as any);
	return data || [];
};

export const setAppEnvVar = async (
	api: Client<paths>,
	appId: string,
	payload: { name: string; value: string }
): Promise<void> => {
	const { error, response } = await api.PUT('/apps/{appId}/env', {
		params: { path: { appId: parseInt(appId) } },
		body: payload
	});
	if (error) throw new ApiError(response.status, error as any);
};

export const deleteAppEnvVar = async (
	api: Client<paths>,
	appId: string,
	key: string
): Promise<void> => {
	const { error, response } = await api.DELETE('/apps/{appId}/env/{key}', {
		params: { path: { appId: parseInt(appId), key } }
	});
	if (error) throw new ApiError(response.status, error as any);
};
export const getAppDeployments = async (
	api: Client<paths>,
	appId: string,
	page: number = 0,
	size: number = 10
) => {
	const { data, error, response } = await api.GET('/apps/{appId}/deployments', {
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
	api: Client<paths>,
	appId: string,
	tail: number = 100,
	sinceSeconds: number = 3600
): Promise<string[]> => {
	const { data, error, response } = await api.GET('/apps/{appId}/logs', {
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
	api: Client<paths>,
	appId: string,
	deploymentId: string
): Promise<string[]> => {
	const { data, error, response } = await api.GET('/apps/{appId}/deployments/{deploymentId}/logs', {
		params: {
			path: { appId: parseInt(appId), deploymentId: parseInt(deploymentId) }
		}
	});

	if (error) throw new ApiError(response.status, error as any);
	return data || [];
};

export const getAppStatus = async (
	api: Client<paths>,
	appId: string
): Promise<components['schemas']['AppStatusDto']> => {
	const { data, error, response } = await api.GET('/apps/{appId}/deployments/status', {
		params: { path: { appId: parseInt(appId) } }
	});
	if (error) throw new ApiError(response.status, error as any);
	return data as NonNullable<typeof data>;
};

export const rollbackDeployment = async (
	api: Client<paths>,
	appId: string,
	deploymentId: string
): Promise<components['schemas']['DeploymentDto']> => {
	const { data, error } = await api.PATCH('/apps/{appId}/deployments/{deploymentId}/rollback', {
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

export const getAppSshUrl = async (
	api: Client<paths>,
	appId: string
): Promise<{ connectionUrl: string }> => {
	const { data, error, response } = await api.GET('/apps/{appId}/terminal' as any, {
		params: { path: { appId: parseInt(appId) } }
	});
	if (error) throw new ApiError(response.status, error as any);
	return data as NonNullable<typeof data>;
};
