import type { PageServerLoad } from './$types';
import { redirect, fail } from '@sveltejs/kit';
import { requireAuth } from '$lib/auth/guards';
import { getRepositories } from '$lib/api/github';
import { createApp } from '$lib/api/apps';
import { ApiError } from '$lib/api/error';
import type { ApiProblemDetail } from '$lib/types/api';
import { clearAuthCookies } from '$lib/auth/cookies';
import { superValidate, message, type ErrorStatus } from 'sveltekit-superforms';
import { zod4 } from 'sveltekit-superforms/adapters';
import { createAppSchema } from '$lib/schemas/app';
import { writeLog } from '$lib/server/logger';
import type { components } from '$lib/types/generated';

export const load: PageServerLoad = async (event) => {
	requireAuth(event);
	writeLog('info', { message: 'Loading /apps/new', pathname: event.url.pathname });

	const form = await superValidate(zod4(createAppSchema));

	try {
		const repos = await getRepositories(event.locals.api);
		writeLog('info', { message: 'Loaded repositories for new app', count: repos?.length });
		return { repos, installationUrl: null, form };
	} catch (err) {
		writeLog('error', {
			message: 'Error loading repositories in /apps/new',
			error: err instanceof Error ? err.message : String(err),
			status: err instanceof ApiError ? err.status : undefined,
			detail: err instanceof ApiError ? JSON.stringify(err.detail) : undefined
		});

		if (err instanceof ApiError) {
			if (err.status === 401) {
				clearAuthCookies(event.cookies);
				throw redirect(302, '/login');
			}

			const detail = err.detail as ApiProblemDetail;
			if (detail?.installationUrl) {
				writeLog('info', {
					message: 'GitHub App installation required',
					installationUrl: detail.installationUrl
				});
				return { repos: [], installationUrl: detail.installationUrl, form };
			}
		}
		return { repos: [], installationUrl: null, form };
	}
};

export const actions = {
	default: async (event) => {
		writeLog('info', { message: 'Starting createApp action', pathname: event.url.pathname });
		const form = await superValidate(event.request, zod4(createAppSchema));

		if (!form.valid) {
			writeLog('warn', { message: 'createApp form validation failed', errors: form.errors });
			return fail(400, { form });
		}

		try {
			const {
				appName,
				appType,
				envVars,
				repoUrl,
				branch,
				rootDirectory,
				port,
				dockerfilePath,
				buildCommand,
				outputDir,
				imageRef
			} = form.data;
			let appConfig: components['schemas']['CreateAppDto']['appConfig'];

			switch (appType) {
				case 'SERVER':
					appConfig = { gitUrl: repoUrl!, gitBranch: branch!, rootDirectory, port, dockerfilePath };
					break;
				case 'STATIC':
					appConfig = {
						gitUrl: repoUrl!,
						gitBranch: branch!,
						rootDirectory,
						buildCommand,
						outputDir
					};
					break;
				case 'DOCKER_IMAGE':
					appConfig = { imageRef: imageRef!, port };
					break;
			}

			const payload: components['schemas']['CreateAppDto'] = {
				appName,
				appType,
				envVars,
				appConfig
			};

			writeLog('info', { message: 'Attempting to create app', appName });
			const response = await createApp(event.locals.api, payload);

			writeLog('info', {
				message: 'App created successfully',
				appName,
				appId: response.app?.id
			});

			return message(form, { app: response.app });
		} catch (err) {
			writeLog('error', {
				message: 'Error creating app',
				error: err instanceof Error ? err.message : String(err),
				status: err instanceof ApiError ? err.status : 500
			});

			if (err instanceof ApiError) {
				if (err.status === 401) {
					clearAuthCookies(event.cookies);
					throw redirect(302, '/login');
				}

				const detail = err.detail as ApiProblemDetail;
				const statusStr = { status: err.status as ErrorStatus } as const;

				if (detail?.fieldErrors) {
					return message(
						form,
						{ type: 'error', text: detail.detail || 'Please fix the errors in the form' },
						statusStr
					);
				}

				if (detail?.installationUrl) {
					return message(
						form,
						{
							type: 'error',
							text: detail.detail || 'GitHub App installation required',
							installationUrl: detail.installationUrl
						},
						statusStr
					);
				}

				return message(form, { type: 'error', text: err.message }, statusStr);
			}

			return message(form, { type: 'error', text: 'An unknown error occurred.' }, { status: 500 });
		}
	}
};
