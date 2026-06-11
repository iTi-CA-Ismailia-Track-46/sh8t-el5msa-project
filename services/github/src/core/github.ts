import { App } from '@octokit/app';
import { Octokit } from '@octokit/core';
import { paginateRest } from '@octokit/plugin-paginate-rest';
import fs from 'fs';
import { logger } from '../util/logger';
import { GITHUB_PRIVATE_KEY_PATH, GITHUB_APP_ID } from '../util/env';

let GITHUB_PRIVATE_KEY: string;
try {
	GITHUB_PRIVATE_KEY = fs.readFileSync(GITHUB_PRIVATE_KEY_PATH, 'utf8');
	logger.info({ keyPath: GITHUB_PRIVATE_KEY_PATH }, 'Loaded GitHub private key');
} catch (err) {
	logger.fatal(
		{ err, keyPath: GITHUB_PRIVATE_KEY_PATH },
		'Failed to read GitHub private key — exiting'
	);
	process.exit(1);
}

const MyOctokit = Octokit.plugin(paginateRest);
export const githubApp = new App({
	appId: GITHUB_APP_ID,
	privateKey: GITHUB_PRIVATE_KEY,
	Octokit: MyOctokit
});

