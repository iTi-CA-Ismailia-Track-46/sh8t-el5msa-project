import { Context } from 'hono';
import { githubApp, githubInternalApp } from '../core/github';
import { webhooks, internalWebhooks } from '../core/webhooks';
import { SERVICE_NAME, GITHUB_OWNER, GITHUB_REPO } from '../util/env';
import type { AppBindings, AppRouteHandler } from '../util/types';
import * as routes from './routes';
import { normalizeRepoUrl } from '../util';
import { type Octokit } from '@octokit/core';

export const verifyRepo: AppRouteHandler<routes.VerifyRepoRoute> = async (c) => {
	const log = c.get('log');
	const body = await c.req.json();
	const { repoUrl, branch = 'main' } = body;

	if (!repoUrl) {
		log.warn('Missing repoUrl in verify request');
		return c.json({ error: 'repoUrl is required' }, 400);
	}

	const repoMatch = repoUrl.match(/github\.com\/([^\/]+)\/([^\/\.]+)/);
	if (!repoMatch) {
		log.warn({ repoUrl }, 'Invalid GitHub repository URL');
		return c.json({ error: 'Invalid GitHub repository URL' }, 400);
	}

	const [, owner, repo] = repoMatch;
	const repoFullName = `${owner}/${repo}`;
	log.info({ repoFullName, branch }, 'Verifying repository access');

	try {
		const { data: installation } = await githubApp.octokit.request(
			'GET /repos/{owner}/{repo}/installation',
			{ owner, repo }
		);

		log.info(
			{ installationId: installation.id, repoFullName },
			'Found installation with repo access'
		);

		const installationOctokit = await githubApp.getInstallationOctokit(installation.id);

		const { data: branchData } = await installationOctokit.request(
			'GET /repos/{owner}/{repo}/branches/{branch}',
			{ owner, repo, branch }
		);

		const commitSha = branchData.commit.sha;

		const verifyResponse = {
			commitSha,
			commitMessage: branchData.commit.commit.message,
			...(branchData.commit.author && {
				authorName: branchData.commit.commit.author?.name,
				authorAvatarUrl: branchData.commit.author.avatar_url
			})
		};
		log.info({ repoFullName, branch, commitSha }, 'Repository verified successfully');

		return c.json({ ...verifyResponse }, 200);
	} catch (err: any) {
		if (err.status === 404) {
			log.warn({ repoFullName }, 'No installation found with access to repository');
			return c.json(
				{
					error: 'GitHub App is not installed on this repository or repository does not exist'
				},
				403
			);
		}

		log.error({ err, repoFullName, branch }, 'Unexpected error during repository verification');
		return c.json(
			{
				error: 'Failed to verify repository access'
			},
			500
		);
	}
};

export const getRepositories: AppRouteHandler<routes.GetRepositoriesRoute> = async (c) => {
	const log = c.get('log');
	const installationId = c.req.query('installationId');

	if (!installationId) {
		log.warn('Missing installationId in get repositories request');
		return c.json({ error: 'installationId query parameter is required' }, 400);
	}

	log.info({ installationId }, 'Fetching repositories for installationId');

	log.info({ installationId, parsed: Number(installationId) }, 'Parsed installationId');

	try {
		const installationOctokit = await githubApp.getInstallationOctokit(Number(installationId));

		const repos = await installationOctokit.paginate(
			'GET /installation/repositories',
			{ per_page: 100 },
			(response) =>
				response.data.map((repo) => ({
					repoUrl: normalizeRepoUrl(repo.clone_url),
					branch: repo.default_branch,
					pushedAt: repo.pushed_at
				}))
		);

		repos.sort(
			(a, b) => new Date(b.pushedAt || '').getTime() - new Date(a.pushedAt || '').getTime()
		);

		log.info({ installationId, repoCount: repos.length }, 'Repositories fetched successfully');
		return c.json({ repositories: repos }, 200);
	} catch (err: any) {
		log.error({ err, status: err.status, message: err.message }, 'Error fetching repositories');
		// 401 happens if a user uninstalled their GitHub app (and old installationId is still in db)
		// so it should be handled as 403 to show GitHub installation prompt to UI / CRUD service
		if (err.status == 401 || err.status === 404) {
			log.warn({ installationId }, 'No installation found for installationId');
			return c.json(
				{
					error: 'GitHub App is not installed for this user or organization'
				},
				403
			);
		}

		log.error({ err, installationId }, 'Unexpected error fetching repositories');
		return c.json(
			{
				error: 'Failed to fetch repositories'
			},
			500
		);
	}
};

export const getUser: AppRouteHandler<routes.GetUserRoute> = async (c) => {
	const log = c.get('log');
	const installationId = c.req.query('installationId');

	if (!installationId) {
		log.warn('Missing installationId in user request');
		return c.json({ error: 'installationId query parameter is required' }, 400);
	}

	log.info({ installationId }, 'Fetching user data for installation');

	try {
		const { data: installation } = await githubApp.octokit.request(
			'GET /app/installations/{installation_id}',
			{ installation_id: Number(installationId) }
		);

		if (!installation.account) {
			log.warn({ installationId }, 'Installation has no associated account');
			return c.json({ error: 'Installation account not found' }, 404);
		}

		const { account } = installation;

		const user =
			'login' in account
				? {
						name: account.login,
						avatarUrl: account.avatar_url,
						type: account.type
					}
				: {
						// "user" is an org
						name: account.slug,
						avatarUrl: account.avatar_url,
						type: 'Organization'
					};

		log.info({ installationId, login: user.name }, 'User data fetched successfully');
		return c.json({ user }, 200);
	} catch (err: any) {
		if (err.status === 404) {
			log.warn({ installationId }, 'Installation not found');
			return c.json({ error: 'Installation not found' }, 404);
		}

		log.error({ err, installationId }, 'Unexpected error fetching user data');
		return c.json({ error: 'Failed to fetch user data' }, 500);
	}
};

export const getToken: AppRouteHandler<routes.GetTokenRoute> = async (c) => {
	const log = c.get('log');
	const body = await c.req.json();
	const { repoUrl } = body;

	if (!repoUrl) {
		log.warn('Missing repoUrl in token request');
		return c.json({ error: 'repoUrl is required' }, 400);
	}

	// Extract owner and repo from the URL
	const repoMatch = repoUrl.match(/github\.com\/([^\/]+)\/([^\/\.]+)/);
	if (!repoMatch) {
		log.warn({ repoUrl }, 'Invalid GitHub repository URL');
		return c.json({ error: 'Invalid GitHub repository URL' }, 400);
	}

	const [, owner, repo] = repoMatch;
	const repoFullName = `${owner}/${repo}`;
	log.info({ repoFullName }, 'Generating scoped installation token');

	try {
		const { data: installation } = await githubApp.octokit.request(
			'GET /repos/{owner}/{repo}/installation',
			{ owner, repo }
		);

		const { data: tokenData } = await githubApp.octokit.request(
			'POST /app/installations/{installation_id}/access_tokens',
			{
				installation_id: installation.id,
				repositories: [repo]
			}
		);

		log.info(
			{ installationId: installation.id, repoFullName },
			'Successfully generated scoped installation token'
		);

		return c.json(
			{
				token: tokenData.token,
				expiresAt: tokenData.expires_at
			},
			200
		);
	} catch (err: any) {
		if (err.status === 404) {
			log.warn({ repoFullName }, 'No installation found with access to repository');
			return c.json(
				{
					error: 'GitHub App is not installed on this repository'
				},
				403
			);
		}

		log.error({ err, repoFullName }, 'Unexpected error generating installation token');
		return c.json(
			{
				error: 'Failed to generate installation token'
			},
			500
		);
	}
};

export const health = (c: Context) => {
	return c.json({ status: 'ok', service: SERVICE_NAME });
};

export const githubWebhook = async (c: Context<AppBindings>) => {
	const log = c.get('log');
	const deliveryId = c.req.header('x-github-delivery');
	const signature = c.req.header('x-hub-signature-256');

	log.debug({ deliveryId }, 'GitHub webhook received');

	try {
		const body = await c.req.json();

		await webhooks.verify(JSON.stringify(body), signature!);
		log.info({ deliveryId }, 'Webhook signature verified');

		await webhooks.receive({
			id: deliveryId!,
			name: 'push',
			payload: body
		});

		return c.json({ message: 'Webhook received and processed' });
	} catch (err) {
		log.warn({ err, deliveryId }, 'Webhook verification failed');
		return c.json({ error: 'Webhook verification failed' }, 401);
	}
};

export const githubInternalWebhook = async (c: Context<AppBindings>) => {
	const log = c.get('log');
	const deliveryId = c.req.header('x-github-delivery');
	const signature = c.req.header('x-hub-signature-256');

	log.debug({ deliveryId }, 'GitHub internal webhook received');

	try {
		const body = await c.req.json();

		await internalWebhooks.verify(JSON.stringify(body), signature!);
		log.info({ deliveryId }, 'Internal webhook signature verified');

		await internalWebhooks.receive({
			id: deliveryId!,
			name: 'push',
			payload: body
		});

		return c.json({ message: 'Internal webhook received and processed' });
	} catch (err) {
		log.warn({ err, deliveryId }, 'Internal webhook verification failed');
		return c.json({ error: 'Webhook verification failed' }, 401);
	}
};

export const reportIssue: AppRouteHandler<routes.ReportIssueRoute> = async (c) => {
	const log = c.get('log');
	const correlationId = c.get('correlationId');
	const body = c.req.valid('json');
	const { title, description, userId, appId, reportCorrelationId, label } = body;

	log.info(
		{
			correlationId,
			userId,
			appId,
			reportCorrelationId,
			hasDescription: !!description,
			labelsProvided: label
		},
		'Processing GitHub issue report request'
	);

	try {
		if (!GITHUB_OWNER || !GITHUB_REPO) {
			log.error(
				{ correlationId },
				'Missing required GITHUB_OWNER or GITHUB_REPO environment variables'
			);
			return c.json({ error: 'GitHub service repository is not configured' }, 500);
		}

		const issueLabels = ['report', label];

		log.debug(
			{ correlationId, owner: GITHUB_OWNER, repo: GITHUB_REPO },
			'Resolving GitHub App installation'
		);

		let installationId: number;
		try {
			const { data } = await githubInternalApp.octokit.request(
				'GET /repos/{owner}/{repo}/installation',
				{ owner: GITHUB_OWNER, repo: GITHUB_REPO }
			);
			installationId = data.id;
		} catch (installErr: any) {
			log.error(
				{
					correlationId,
					status: installErr.status,
					message: installErr.message
				},
				'Failed to resolve GitHub App installation ID'
			);
			return c.json({ error: 'Internal configuration error with GitHub authentication' }, 500);
		}

		const octokit = await githubInternalApp.getInstallationOctokit(installationId);

		const reporter = `\n\nReported by User ID: ${userId}${` on App ${appId === 0 ? 'sh8t-el5msa' : appId}`} ${reportCorrelationId ? ` With correlationId : ${reportCorrelationId}` : ''}`;
		const mentions = ''; // `\n\n@YoussefKhalidAli @kofta999 @AdhamAyad`;

		const response = await octokit.request('POST /repos/{owner}/{repo}/issues', {
			owner: GITHUB_OWNER,
			repo: GITHUB_REPO,
			title: title,
			body: description + reporter + mentions,
			labels: issueLabels
		});

		log.info(
			{ correlationId, issueNumber: response.data.number },
			'GitHub issue reported successfully'
		);
		return c.json({ issueNumber: response.data.number }, 200);
	} catch (err: any) {
		const status = err.status || 500;
		const errorMessage = err.message || 'Unknown error occurred';

		log.error(
			{
				correlationId,
				status,
				message: errorMessage,
				githubErrors: err.response?.data?.errors
			},
			'Error communicating with GitHub Issues API'
		);

		const isClientError = status >= 400 && status < 500;
		const returnStatus = isClientError ? status : 500;
		const returnMessage = isClientError
			? errorMessage
			: 'Internal server error while reporting issue';

		return c.json({ error: returnMessage }, returnStatus);
	}
};
