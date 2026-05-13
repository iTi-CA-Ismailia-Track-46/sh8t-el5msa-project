import type {
	AppCreatedDto,
	AppDetailsDto,
	AppDto,
	CreateAppRequest,
	DeploymentDto,
	EnvVarDto
} from '$lib/types/api';
import { requestJson } from './http';

export const getApps = (token: string): Promise<AppDto[]> =>
	requestJson<AppDto[]>('/api/apps', {}, token);

export const createApp = (token: string, payload: CreateAppRequest): Promise<AppCreatedDto> =>
	requestJson<AppCreatedDto>(
		'/api/apps',
		{
			method: 'POST',
			body: JSON.stringify(payload)
		},
		token
	);

export const getAppDetails = (token: string, appId: string): Promise<AppDetailsDto> =>
	requestJson<AppDetailsDto>(`/api/apps/${appId}`, {}, token);

export const redeployApp = (token: string, appId: string): Promise<DeploymentDto> =>
	requestJson<DeploymentDto>(
		`/api/apps/${appId}/redeploy`,
		{
			method: 'POST'
		},
		token
	);

export const deleteApp = async (token: string, appId: string): Promise<void> => {
	await requestJson<void>(
		`/api/apps/${appId}`,
		{
			method: 'DELETE'
		},
		token
	);
};

export const getAppEnvVars = (token: string, appId: string): Promise<EnvVarDto[]> =>
	requestJson<EnvVarDto[]>(`/api/apps/${appId}/env`, {}, token);

export const setAppEnvVar = async (
	token: string,
	appId: string,
	payload: EnvVarDto
): Promise<void> => {
	await requestJson<void>(
		`/api/apps/${appId}/env`,
		{
			method: 'PUT',
			body: JSON.stringify(payload)
		},
		token
	);
};

export const deleteAppEnvVar = async (token: string, appId: string, key: string): Promise<void> => {
	await requestJson<void>(
		`/api/apps/${appId}/env/${encodeURIComponent(key)}`,
		{
			method: 'DELETE'
		},
		token
	);
};
