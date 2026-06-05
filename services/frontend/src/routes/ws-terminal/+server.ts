import type { RequestHandler } from '@sveltejs/kit';
import { error } from '@sveltejs/kit';

export const GET: RequestHandler = async ({ request, locals }) => {
	// 1. Check for Authentication
	if (!locals.token) {
		throw error(401, 'Unauthorized');
	}

	// 2. Get the target WebSocket URL from query params
	const url = new URL(request.url);
	const connectionUrl = url.searchParams.get('target');

	if (!connectionUrl) {
		throw error(400, 'Missing target connection URL');
	}

	// 3. Upgrade the request to a WebSocket
	// This is a Bun-specific feature exposed by svelte-adapter-bun
	const { socket, response } = Bun.upgradeWebSocket(request);

	if (!socket) {
		throw error(500, 'Failed to upgrade WebSocket');
	}

	// 4. Create a WebSocket connection to the backend terminal service
	const backendWs = new WebSocket(connectionUrl);

	// 5. Pipe data between the client and the backend
	socket.addEventListener('open', () => {
		console.log('Client socket opened');
		backendWs.addEventListener('open', () => {
			console.log('Backend socket opened');
		});
	});

	socket.addEventListener('message', (event) => {
		if (backendWs.readyState === WebSocket.OPEN) {
			backendWs.send(event.data);
		}
	});

	socket.addEventListener('close', (event) => {
		console.log('Client socket closed', event.code, event.reason);
		if (backendWs.readyState < WebSocket.CLOSING) {
			backendWs.close(event.code, event.reason);
		}
	});

	socket.addEventListener('error', (err) => {
		console.error('Client socket error:', err);
		if (backendWs.readyState < WebSocket.CLOSING) {
			backendWs.close(1011, 'Client error');
		}
	});

	// Forward messages from backend to client
	backendWs.addEventListener('message', (event) => {
		if (socket.readyState === WebSocket.OPEN) {
			socket.send(event.data);
		}
	});

	backendWs.addEventListener('close', (event) => {
		console.log('Backend socket closed', event.code, event.reason);
		if (socket.readyState < WebSocket.CLOSING) {
			socket.close(event.code, event.reason);
		}
	});

	backendWs.addEventListener('error', (err) => {
		console.error('Backend socket error:', err);
		if (socket.readyState < WebSocket.CLOSING) {
			socket.close(1011, 'Backend error');
		}
	});

	return response;
};
