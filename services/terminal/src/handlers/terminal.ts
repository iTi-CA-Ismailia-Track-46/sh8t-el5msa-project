import type { Handler } from 'hono';
import type { HonoEnv, Terminal, ExtendedWebSocket } from '../util/types';
import { upgradeWebSocket } from 'hono/bun';
import { sessionManager } from '../services/session';
import { attachTerminal, resolvePodForDeployment } from '../services/kubernetes';
import type { WSContext, WSMessageReceive } from 'hono/ws';

export const terminalHandler: Handler<HonoEnv> = upgradeWebSocket((c) => {
	const log = c.get('log');
	const deploymentName = c.get('deploymentName') || '';
	const namespace = c.get('namespace') || 'apps';
	const containerName = c.get('containerName') || (undefined as any);
	const entry = c.get('entry') || '/bin/bash';
	const userId = c.get('userId') as string;

	let terminal: Terminal;

	return {
		async onOpen(_event, ws) {
			sessionManager.addConnection(userId, ws.raw as ExtendedWebSocket);

			log.info(
				{ userId, deploymentName, namespace, containerName, entry },
				'Terminal session opening'
			);

			let podName: string;
			let resolvedContainerName = containerName;

			try {
				const podInfo = await resolvePodForDeployment(namespace, deploymentName);

				podName = podInfo.podName;
				resolvedContainerName = podInfo.containerName;
			} catch (err) {
				log.error({ err, deploymentName }, 'Failed to find pod for deployment');
				ws.send(
					`\r\nError finding pod for deployment ${deploymentName}: ${err instanceof Error ? err.message : String(err)}\r\n`
				);
				ws.close();
				return;
			}

			terminal = await attachTerminal(
				namespace,
				podName,
				resolvedContainerName,
				entry,
				ws,
				userId,
				log
			);
		},
		onMessage(event: { data: WSMessageReceive }, ws: WSContext) {
			sessionManager.registerActivity(ws.raw as ExtendedWebSocket);

			const message = String(event.data).replace(/\n/g, '\r');

			if (terminal) {
				terminal.write(message);
			} else {
				log.warn('Message received before terminal was ready, dropping.');
			}
		},
		onPong(_event: unknown, ws: WSContext) {
			log.debug('WS onPong triggered');
			sessionManager.heartbeat(ws.raw as ExtendedWebSocket);
		},
		onClose(event: { code: number; reason: string }, ws: WSContext) {
			log.info(
				{ userId, code: event.code, reason: event.reason },
				'Terminal session closing (onClose)'
			);
			sessionManager.removeSession(userId, ws.raw as ExtendedWebSocket);

			if (terminal) {
				terminal.end();
			}
		}
	};
});
