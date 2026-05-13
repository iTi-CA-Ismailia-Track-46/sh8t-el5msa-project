export const proxyJson = async (
	request: Request,
	url: string,
	method: 'GET' | 'POST' | 'PUT' | 'DELETE'
): Promise<Response> => {
	const headers = new Headers();
	const authHeader = request.headers.get('authorization');

	if (authHeader) {
		headers.set('authorization', authHeader);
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
		responseHeaders.set('set-cookie', setCookie);
	}

	return new Response(upstream.body, {
		status: upstream.status,
		headers: responseHeaders
	});
};
