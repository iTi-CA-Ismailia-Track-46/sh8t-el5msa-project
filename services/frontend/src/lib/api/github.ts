import { createApiClient } from './client';
import { ApiError } from './error';

export const addInstallationToUser = async (
	token: string,
	installationId: string
): Promise<void> => {
	const client = createApiClient(token);
	const { error, response } = await client.POST('/github/installations', {
		body: {
			installationId
		}
	});
	const status = response.status;

	if (error) throw new ApiError(status, error);
};
