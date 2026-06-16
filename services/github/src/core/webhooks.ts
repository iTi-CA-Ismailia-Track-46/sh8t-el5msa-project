import { Webhooks } from '@octokit/webhooks';
import { logger } from '../util/logger';
import { randomUUID } from 'crypto';
import {
	GITHUB_WEBHOOK_SECRET,
	GITHUB_INTERNAL_WEBHOOK_SECRET,
	DEPLOY_TARGET_URL,
	CORRELATION_ID_HEADER
} from '../util/env';
import { deployInfraFolder, cloneRepo } from './kapp';
import { normalizeRepoUrl } from '../util';

export const webhooks = new Webhooks({ secret: GITHUB_WEBHOOK_SECRET });

webhooks.on('push', async (event) => {
	const { repository, ref, after, installation, head_commit } = event.payload;

	if (!ref || !repository) {
		logger.warn("Received payload without 'ref' or 'repository'. Skipping.");
		return;
	}

	const branch = ref.replace('refs/heads/', '');
	const commitSha = after;
	const cloneUrl = repository.clone_url;
	const installationId = installation?.id;
	const repoUrl = normalizeRepoUrl(cloneUrl);

	const log = logger.child({
		event: 'push',
		repo: repository.full_name,
		branch,
		commitSha,
		installationId
	});

	log.info('Processing push webhook');

	const deployRequest = {
		repoUrl,
		branch,
		commitSha,
		...(head_commit && {
			commitMessage: head_commit.message,
			authorName: head_commit.author.name,
			authorAvatarUrl:
				head_commit.author.username && `https://github.com/${head_commit.author.username}.png`
		})
	};

	try {
		log.debug(
			{ deployTarget: DEPLOY_TARGET_URL, payload: deployRequest },
			'Posting to deploy endpoint'
		);

		const response = await fetch(DEPLOY_TARGET_URL, {
			method: 'POST',
			headers: {
				'Content-Type': 'application/json',
				[CORRELATION_ID_HEADER]: randomUUID()
			},
			body: JSON.stringify(deployRequest)
		});

		const responseText = await response.text();

		if (!response.ok) {
			log.error(
				{
					statusCode: response.status,
					body: responseText,
					deployTarget: DEPLOY_TARGET_URL
				},
				'Deploy endpoint returned non-2xx response'
			);
		} else {
			log.info({ statusCode: response.status, body: responseText }, 'Deploy request accepted');
		}
	} catch (err) {
		log.error({ err, deployTarget: DEPLOY_TARGET_URL }, 'Failed to reach deploy endpoint');
	}
});

webhooks.onError((error) => {
	logger.error({ err: error }, 'Unhandled webhook error');
});

export const internalWebhooks = new Webhooks({ secret: GITHUB_INTERNAL_WEBHOOK_SECRET });

internalWebhooks.on('push', async (event) => {
	const { repository, ref, after, installation, commits } = event.payload;

	if (!ref || !repository) {
		logger.warn("Internal webhook: received payload without 'ref' or 'repository'. Skipping.");
		return;
	}

	const branch = ref.replace('refs/heads/', '');
	const commitSha = after;
	const repoUrl = normalizeRepoUrl(repository.clone_url);
	const installationId = installation?.id;

	const log = logger.child({
		event: 'push',
		source: 'internal-app',
		repo: repository.full_name,
		branch,
		commitSha,
		installationId
	});

	log.info('Processing internal push webhook');

	const changedPaths = new Set<string>();
	for (const commit of commits ?? []) {
		for (const path of [...commit.added, ...commit.modified]) {
			changedPaths.add(path);
		}
	}

	log.debug({ changedPaths: [...changedPaths] }, 'Resolved changed paths');

	const touchedServices = new Set<string>();
	const touchedInfra = new Set<string>();

	for (const path of changedPaths) {
		const parts = path.split('/');

		if (parts[0] === 'services' && parts.length >= 3) {
			touchedServices.add(`${parts[0]}/${parts[1]}`);
		} else if (parts[0] === 'infra' && parts[1] === 'k8s' && parts.length >= 4) {
			touchedInfra.add(`${parts[0]}/${parts[1]}/${parts[2]}`);
		}
	}

	log.info(
		{ touchedServices: [...touchedServices], touchedInfra: [...touchedInfra] },
		'Resolved changed roots'
	);

	const serviceDeployments = [...touchedServices].map(async (rootDirectory) => {
		const payload = {
			appConfig: {
				commitSha,
				gitBranch: branch,
				gitUrl: repoUrl,
				rootDirectory,
				dockerfilePath: '',
				port: 0,
				appType: 'SERVER'
			}
		};

		const serviceLog = log.child({ rootDirectory });
		serviceLog.info('Sending service deploy request');

		try {
			const response = await fetch(DEPLOY_TARGET_URL, {
				method: 'POST',
				headers: {
					'Content-Type': 'application/json',
					[CORRELATION_ID_HEADER]: randomUUID()
				},
				body: JSON.stringify(payload)
			});

			const responseText = await response.text();

			if (!response.ok) {
				serviceLog.error(
					{ statusCode: response.status, body: responseText },
					'Deploy endpoint returned non-2xx response'
				);
			} else {
				serviceLog.info({ statusCode: response.status }, 'Service deploy request accepted');
			}
		} catch (err) {
			serviceLog.error({ err }, 'Failed to reach deploy endpoint for service');
		}
	});

	await cloneRepo(Number(installationId));

	const infraDeployments = [...touchedInfra].map(async (rootDirectory) => {
		const k8sLog = log.child({ rootDirectory });
		k8sLog.info('K8s infra change detected, deploying');

		try {
			await deployInfraFolder(rootDirectory, installationId!);
			k8sLog.info('Infra deploy completed successfully');
		} catch (err) {
			k8sLog.error({ err }, 'Infra deploy failed');
		}
	});

	await Promise.all([...serviceDeployments, ...infraDeployments]);
});

internalWebhooks.onError((error) => {
	logger.error({ err: error }, 'Unhandled internal webhook error');
});
