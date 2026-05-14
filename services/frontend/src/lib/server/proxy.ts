export const proxyJson = async (
	request: Request,
	url: string,
	method: 'GET' | 'POST' | 'PUT' | 'DELETE'
): Promise<Response> => {
	const headers = new Headers();
	const authHeader = request.headers.get('authorization');
	const cookieHeader = request.headers.get('cookie');

	if (authHeader) {
		headers.set('authorization', authHeader);
	}
	if (cookieHeader) {
		headers.set('cookie', cookieHeader);
	}

	let body: string | undefined;
	if (method === 'POST' || method === 'PUT') {
		body = await request.text();
		if (body) {
			headers.set('content-type', 'application/json');
		}
	}

	const upstream = await fetch(url, {
		method,
		headers,
		body
	});

	const responseHeaders = new Headers();
	const contentType = upstream.headers.get('content-type');
	if (contentType) {
		responseHeaders.set('content-type', contentType);
	}

	const setCookie = upstream.headers.get('set-cookie');
	if (setCookie) {
		responseHeaders.set(
			'set-cookie',
			setCookie.replace(/Path=\/api\/v1\/auth\/refresh/gi, 'Path=/api/auth/refresh')
		);
	}

	return new Response(upstream.body, {
		status: upstream.status,
		headers: responseHeaders
	});
};
