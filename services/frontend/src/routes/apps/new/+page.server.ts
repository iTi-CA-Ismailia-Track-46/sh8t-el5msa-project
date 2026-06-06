import type { PageServerLoad } from './$types';
import { redirect } from '@sveltejs/kit';
import { requireAuth } from '$lib/auth/guards';
import { getRepositories } from '$lib/api/github';
import { createApp } from '$lib/api/apps';
import { ApiError } from '$lib/api/error';
import type { ApiProblemDetail } from '$lib/types/api';
import { clearAuthCookies } from '$lib/auth/cookies';
import { superValidate, message } from 'sveltekit-superforms';
import { zod4 } from 'sveltekit-superforms/adapters';
import { createAppSchema, type CreateAppValues } from '$lib/schemas/app';
import { fail } from '@sveltejs/kit';

import { writeLog } from '$lib/server/logger';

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

		if (err instanceof ApiError && err.status === 401) {
			clearAuthCookies(event.cookies);
			throw redirect(302, '/login');
		}
		if (err instanceof ApiError) {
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
			const data = form.data;
			writeLog('info', { message: 'Attempting to create app', appName: data.appName });
			const response = await createApp(event.locals.api, {
				appName: data.appName,
				repoUrl: data.repoUrl,
				branch: data.branch,
				appType: data.appType,
				rootDirectory: data.rootDirectory,
				dockerfilePath: data.appType === 'SERVER' ? data.dockerfilePath : undefined,
				envVars: data.envVars,
				port: data.appType === 'SERVER' ? Number(data.port) : undefined,
				buildCommand: data.appType === 'STATIC' ? data.buildCommand : undefined,
				outputDir: data.appType === 'STATIC' ? data.outputDir : undefined
			});
			writeLog('info', {
				message: 'App created successfully',
				appName: data.appName,
				appId: response.app?.id
			});
			// Can't use redirect here because we want to show a toast on the next page
			// We will do a client-side redirect instead, this just completes the action.
			return message(form, { app: response.app });
		} catch (err) {
			writeLog('error', {
				message: 'Error creating app',
				error: err instanceof Error ? err.message : String(err),
				status: err instanceof ApiError ? err.status : 500,
				detail: err instanceof ApiError ? JSON.stringify(err.detail) : undefined
			});

			if (err instanceof ApiError) {
				if (err.status === 401) {
					clearAuthCookies(event.cookies);
					throw redirect(302, '/login');
				}
				const detail = err.detail as ApiProblemDetail;

				if (detail?.fieldErrors) {
					return message(
						form,
						{
							type: 'error',
							text: detail.detail || 'Please fix the errors in the form'
						},
						// @ts-expect-error err.status is a status code
						{ status: err.status }
					);
				}

				if (detail && detail.installationUrl) {
					return message(
						form,
						{
							type: 'error',
							text: detail.detail || 'GitHub App installation required',
							installationUrl: detail.installationUrl
						},
						// @ts-expect-error err.status is a status code
						{ status: err.status }
					);
				}

				return message(
					form,
					{ type: 'error', text: err.message },
					{
						// @ts-expect-error err.status is a status code
						status: err.status
					}
				);
			}

			// Unknown error
			return message(form, { type: 'error', text: 'An unknown error occurred.' }, { status: 500 });
		}
	}
};
