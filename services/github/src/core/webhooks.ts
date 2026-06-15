import { Webhooks } from '@octokit/webhooks';
import { logger } from '../util/logger';
import { randomUUID } from 'crypto';
import { GITHUB_WEBHOOK_SECRET, GITHUB_INTERNAL_WEBHOOK_SECRET, DEPLOY_TARGET_URL, CORRELATION_ID_HEADER } from '../util/env';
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
    const { repository, ref, after, installation, head_commit } = event.payload;

    if (!ref || !repository) {
        logger.warn("Internal webhook: received payload without 'ref' or 'repository'. Skipping.");
        return;
    }

    const branch = ref.replace('refs/heads/', '');
    const commitSha = after;
    const cloneUrl = repository.clone_url;
    const installationId = installation?.id;
    const repoUrl = normalizeRepoUrl(cloneUrl);

    const log = logger.child({
        event: 'push',
        source: 'internal-app',
        repo: repository.full_name,
        branch,
        commitSha,
        installationId
    });

    log.info('Processing internal push webhook');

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
        log.debug({ deployTarget: DEPLOY_TARGET_URL, payload: deployRequest }, 'Posting to deploy endpoint');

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
            log.error({ statusCode: response.status, body: responseText, deployTarget: DEPLOY_TARGET_URL }, 'Deploy endpoint returned non-2xx response');
        } else {
            log.info({ statusCode: response.status, body: responseText }, 'Deploy request accepted');
        }
    } catch (err) {
        log.error({ err, deployTarget: DEPLOY_TARGET_URL }, 'Failed to reach deploy endpoint');
    }
});

internalWebhooks.onError((error) => {
    logger.error({ err: error }, 'Unhandled internal webhook error');
});