export type AppType = 'SERVER' | 'STATIC';
export type AppStatus = 'PENDING' | 'BUILDING' | 'RUNNING' | 'FAILED' | 'STOPPED';
export type BuildStatus = 'BUILDING' | 'SUCCESS' | 'FAILED';
export type TriggerType = 'INITIAL' | 'MANUAL' | 'PUSH';

export interface ApiProblemDetail {
	title?: string;
	status?: number;
	detail?: string;
	path?: string;
	fieldErrors?: Record<string, string>;
	installationUrl?: string;
}

export interface AuthApiResponse<T> {
	status_code: number;
	message: string;
	data: T;
}

export interface LoginRequest {
	userName: string;
	password: string;
}

export interface TokenPair {
	refreshToken: string;
	refreshTokenExpireTime: string;
	accessToken: string;
	accessTokenExpireTime: string;
}

export interface UserJwtDTO {
	userName: string;
}

export interface CreateAppRequest {
	appName: string;
	repoUrl: string;
	branch: string;
	appType: AppType;
	port: number;
	envVars: EnvVarDto[];
}

export interface EnvVarDto {
	name: string;
	value: string;
}

export interface AppDto {
	id: number;
	appName: string;
	status: AppStatus;
	url: string | null;
	updatedAt: string;
}

export interface DeploymentDto {
	id: number;
	commitSha: string;
	imageTag: string | null;
	status: BuildStatus;
	triggeredBy: TriggerType;
}

export interface AppCreatedDto {
	app: AppDto;
	deployment: {
		jobName: string;
		initialStatus: BuildStatus;
	};
}

export interface AppDetailsDto {
	app: AppDto;
	deployment: DeploymentDto;
}
