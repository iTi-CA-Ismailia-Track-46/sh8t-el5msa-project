import { spawnSync, type SpawnSyncReturns } from 'child_process';
import fs from 'fs';
import { join } from 'path';
import { parse as parseYaml, parseAllDocuments  } from 'yaml';
import git from 'isomorphic-git';
import http from 'isomorphic-git/http/node';
import { logger } from '../util/logger';
import { githubInternalApp } from './github';
import { GITHUB_OWNER, GITHUB_REPO } from '../util/env';
import { type KappResult } from "../util/types"

const REPO_DIR = '/tmp/repo';

function run(cmd: string, args: string[], input?: string): KappResult {
	const result: SpawnSyncReturns<string> = spawnSync(cmd, args, {
		encoding: 'utf8',
		env: { ...process.env, HOME: '/root' },
		...(input !== undefined && { input })
	});

	return {
		success: result.status === 0,
		stdout: result.stdout ?? '',
		stderr: result.stderr ?? ''
	};
}

function getNamespace(folderPath: string): string {
    let namespace = 'sh8t-el5msa';

    if (fs.existsSync(join(folderPath, 'chart.yml'))) {
        const { namespace: ns } = parseYaml(fs.readFileSync(join(folderPath, 'chart.yml'), 'utf8')) as { namespace: string };
        return ns;
    }

    const excluded = new Set(['chart.yml', 'helm.yml', 'kustomization.yml']);
    const yamls = fs.readdirSync(folderPath)
        .filter(f => f.endsWith('.yml') && !excluded.has(f));

    for (const file of yamls) {
        const docs = parseAllDocuments(fs.readFileSync(join(folderPath, file), 'utf8'));
        for (const doc of docs) {
            const ns = (doc.toJS() as any)?.metadata?.namespace;
            if (ns) return ns;
        }
    }

    return namespace;
}

async function getCloneToken(installationId: number): Promise<string> {
	const { data } = await githubInternalApp.octokit.request(
		'POST /app/installations/{installation_id}/access_tokens',
		{
			installation_id: installationId,
			repositories: [GITHUB_REPO!]
		}
	);
	return data.token;
}

export async function cloneRepo(installationId: number): Promise<void> {
	const log = logger.child({ fn: 'cloneRepo' });
	const url = `https://github.com/${GITHUB_OWNER}/${GITHUB_REPO}.git`;

	const onAuth = async () => {
		const token = await getCloneToken(installationId);
		return { username: 'x-access-token', password: token };
	};

	if (fs.existsSync(join(REPO_DIR, '.git'))) {
		log.info('Repo exists, pulling');
		await git.pull({
			fs,
			http,
			dir: REPO_DIR,
			url,
			ref: 'master',
			singleBranch: true,
			onAuth
		});
		log.info('Pull succeeded');
	} else {
		log.info('Cloning repo');
		fs.mkdirSync(REPO_DIR, { recursive: true });
		await git.clone({
			fs,
			http,
			dir: REPO_DIR,
			url,
			ref: 'master',
			singleBranch: true,
			depth: 1,
			onAuth
		});
		log.info('Clone succeeded');
	}
}

function deployHelm(
	appName: string,
	folderPath: string,
	log: ReturnType<typeof logger.child>
): KappResult {
	const chartFile = join(folderPath, 'chart.yml');
	const valuesFile = join(folderPath, 'helm.yml');

	const { chart, repo, namespace, version } = parseYaml(
		fs.readFileSync(chartFile, 'utf8')
	) as { chart: string; repo: string; namespace: string; version: string };

	log.info({ chart, repo, namespace, version }, 'Rendering Helm chart');

	const addRepo = run('helm', ['repo', 'add', appName, repo]);
	if (!addRepo.success && !addRepo.stderr.includes('already exists')) {
		return addRepo;
	}

	run('helm', ['repo', 'update']);

	const templateArgs = [
		'template', appName, `${appName}/${chart}`,
		'--version', version,
		'--namespace', namespace,
		'--skip-tests',
		...(fs.existsSync(valuesFile) ? ['-f', valuesFile] : [])
	];

	const template = run('helm', templateArgs);
	if (!template.success) return template;

	return run(
		'kapp',
		['deploy', '-a', appName, '-f', '-', '-y', '--namespace', namespace],
		template.stdout
	);
}

function deployKustomize(appName: string, folderPath: string, log: ReturnType<typeof logger.child>): KappResult {
	log.info({ appName }, 'Running kubectl kustomize');

	const kustomize = run('kustomize', ['build', folderPath])
	if (!kustomize.success) return kustomize;

	return run(
		'kapp',
		['deploy', '-a', appName, '-f', '-', '-y'],
		kustomize.stdout
	);
}

function deployPlain(appName: string, folderPath: string, namespace: string): KappResult {
    const excluded = new Set(['chart.yml', 'helm.yml', 'kustomization.yml']);
    const files = fs.readdirSync(folderPath)
        .filter(f => f.endsWith('.yml') && !excluded.has(f))
        .map(f => join(folderPath, f));

    return run('kapp', [
        'deploy', '-a', appName,
		'--namespace', namespace,
        ...files.flatMap(f => ['-f', f]),
        '-y'
    ]);
}

export async function deployInfraFolder(
	rootDirectory: string,
	installationId: number
): Promise<void> {
	const log = logger.child({ fn: 'deployInfraFolder', rootDirectory });

	const folderPath = join(REPO_DIR, rootDirectory);
	if (!fs.existsSync(folderPath)) {
		log.warn('Folder does not exist in repo, skipping');
		return;
	}

	const appName = rootDirectory.split('/').at(-1)!;
	const isHelm = fs.existsSync(join(folderPath, 'chart.yml'));
	const isKustomize =
		fs.existsSync(join(folderPath, 'kustomization.yml'))
	const hasRawYamls = fs
		.readdirSync(folderPath)
		.some(
			(f) =>
				(f.endsWith('.yml')) &&
				f !== 'chart.yml' &&
				f !== 'helm.yml' &&
				f !== 'kustomization.yml'
		);

	log.info({ isHelm, isKustomize, hasRawYamls, appName }, 'Starting deploy');

	if (isHelm) {
		const result = deployHelm(appName, folderPath, log);
		if (!result.success) {
			log.error({ stderr: result.stderr, stdout: result.stdout }, 'Helm deploy failed');
			throw new Error(`kapp helm deploy failed for ${appName}: ${result.stderr}`);
		}
		log.info('Helm deploy succeeded');
	}

	if (isKustomize) {
		const result = deployKustomize(`${appName}-kustomization`, folderPath, log);
		if (!result.success) {
			log.error({ stderr: result.stderr, stdout: result.stdout }, 'Kustomize deploy failed');
			throw new Error(`kapp kustomize deploy failed for ${appName}: ${result.stderr}`);
		}
		log.info('Kustomize deploy succeeded');
	}

	if (hasRawYamls) {
		
		const namespace = getNamespace(folderPath)

		const result = deployPlain(isHelm ? `${appName}-plain` : appName, folderPath, namespace);
		if (!result.success) {
			log.error({ stderr: result.stderr, stdout: result.stdout }, 'Plain deploy failed');
			throw new Error(`kapp plain deploy failed for ${appName}: ${result.stderr}`);
		}
		log.info('Plain deploy succeeded');
	}

	if (!isHelm && !isKustomize && !hasRawYamls) {
		log.warn('No deployable resources found in folder, skipping');
	}
}