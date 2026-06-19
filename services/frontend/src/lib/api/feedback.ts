import type { components, paths } from '$lib/types/generated';
import type { Client } from 'openapi-fetch';
import { ApiError } from './error';

export type SubmitFeedbackDto = components['schemas']['SubmitFeedbackDto'];

export const submitFeedback = async (
	api: Client<paths>,
	feedback: SubmitFeedbackDto
): Promise<void> => {
	const { error, response } = await api.POST('/feedback', {
		body: feedback
	});

	const status = response.status;
	if (error) throw new ApiError(status, error);
};
