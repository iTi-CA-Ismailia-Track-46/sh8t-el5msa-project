import { AppsV1Api, CoreV1Api, Exec, KubeConfig, V1Pod, V1Status } from '@kubernetes/client-node';
import { WebSocketWritableStream } from '../util/stream';
import { PassThrough } from 'stream';
import type { WSContext } from 'hono/ws';
import type { Logger } from 'pino';
import type { Terminal } from '../util/types';

const kc = new KubeConfig();
kc.loadFromDefault();
const appsApi = kc.makeApiClient(AppsV1Api);
const coreApi = kc.makeApiClient(CoreV1Api);
const k8sExec = new Exec(kc);

export async function resolvePodForDeployment(
	namespace: string,
	deploymentName: string
): Promise<{ podName: string; containerName: string }> {
	const deploy = await appsApi.readNamespacedDeployment({
		name: deploymentName,
		namespace
	});

	const containerName = deploy.spec?.template.spec?.containers[0]?.name;

	if (!containerName) {
		throw new Error(`No container name found for deployment ${deploymentName}`);
	}

	const selector = deploy.spec?.selector?.matchLabels;
	if (!selector) {
		throw new Error(`No selector found for deployment ${deploymentName}`);
	}

	const labelSelector = Object.entries(selector)
		.map(([k, v]) => `${k}=${v}`)
		.join(',');

	const pods = await coreApi.listNamespacedPod({
		namespace,
		labelSelector
	});

	const runningPod = pods.items.find((p: V1Pod) => p.status?.phase === 'Running');
	if (!runningPod || !runningPod.metadata?.name) {
		throw new Error(`No running pods found for deployment ${deploymentName}`);
	}

	const podName = runningPod.metadata.name;

	return { podName, containerName };
}

export async function attachTerminal(
	namespace: string,
	podName: string,
	containerName: string,
	entry: string,
	ws: WSContext,
	userId: string,
	log: Logger
): Promise<Terminal> {
	let stdin = new PassThrough();
	let wsStream = new WebSocketWritableStream(ws);

	const runExec = async (resolvedEntry: string, isFallback = false) => {
		const FALLBACK_SHELLS = ['/bin/sh', '/bin/ash', '/busybox/sh'];

		if (isFallback) {
			stdin = new PassThrough();
			wsStream = new WebSocketWritableStream(ws);
		}

		try {
			log.debug({ entry: resolvedEntry, isFallback }, 'Executing terminal command');
			await k8sExec.exec(
				namespace,
				podName,
				containerName,
				[resolvedEntry],
				wsStream,
				wsStream,
				stdin,
				true, // TTY mode
				(status: V1Status) => {
					log.info(
						{
							userId,
							status: status.status,
							k8sMessage: status.message,
							entry: resolvedEntry,
							isFallback
						},
						'Terminal session closed by Kubernetes'
					);

					if (status.status === 'Failure' && !isFallback) {
						const nextShell = FALLBACK_SHELLS.find((s) => s !== resolvedEntry);
						if (nextShell) {
							log.warn(
								{ entry: resolvedEntry, fallback: nextShell },
								'Entry failed, trying fallback'
							);
							ws.send(
								`\r\n\x1b[33m${resolvedEntry} failed, retrying with ${nextShell}...\x1b[0m\r\n`
							);

							runExec(nextShell, true).catch((err) => {
								log.error({ err, shell: nextShell }, 'Fallback failed to connect');
							});
							return;
						}
					}

					if (status.status === 'Failure') {
						ws.send(`\r\n\x1b[31mTerminal failed: ${status.message || 'Unknown error'}\x1b[0m\r\n`);
					} else {
						ws.send(`\r\nSession closed with status: ${status.status}\r\n`);
					}
					ws.close();
				}
			);
		} catch (err) {
			log.error({ err, entry: resolvedEntry }, 'Network error starting terminal session');
			ws.send(`\r\nConnection failed: ${err instanceof Error ? err.message : String(err)}\r\n`);
			ws.close();
		}
	};

	await runExec(entry);

	return {
		write: (message: string) => {
			if (stdin && !stdin.writableEnded) {
				stdin.write(message);
			}
		},
		end: () => {
			if (stdin && !stdin.writableEnded) {
				stdin.end();
			}
		}
	};
}
