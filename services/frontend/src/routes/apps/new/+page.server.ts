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

export const load: PageServerLoad = async (event) => {
	requireAuth(event);

	const form = await superValidate(zod4(createAppSchema));

	try {
		const repos = await getRepositories(event.locals.api);
		return { repos, installationUrl: null, form };
	} catch (err) {
		if (err instanceof ApiError && err.status === 401) {
			clearAuthCookies(event.cookies);
			throw redirect(302, '/login');
		}
		if (err instanceof ApiError) {
			const detail = err.detail as ApiProblemDetail;
			if (detail?.installationUrl) {
				return { repos: [], installationUrl: detail.installationUrl, form };
			}
		}
		return { repos: [], installationUrl: null, form };
	}
};

export const actions = {
	default: async (event) => {
		const form = await superValidate(event.request, zod4(createAppSchema));
		if (!form.valid) {
			return fail(400, { form });
		}

		try {
			const data = form.data;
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
			// Can't use redirect here because we want to show a toast on the next page
			// We will do a client-side redirect instead, this just completes the action.
			return message(form, { app: response.app });
		} catch (err) {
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
