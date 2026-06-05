import { toast } from 'svelte-sonner';
import { ApiError } from '$lib/api/error';

export const showApiErrorToast = (err: unknown, defaultMessage: string = 'An error occurred') => {
	let message = defaultMessage;
	let correlationId: string | undefined;

	if (err instanceof ApiError) {
		message = err.message;
		if ('correlationId' in err.detail) {
			correlationId = (err.detail as { correlationId: string }).correlationId;
		}
	} else if (err instanceof Error) {
		message = err.message;
	}

	if (correlationId) {
		toast.error(message, {
			action: {
				label: 'Copy ID',
				onClick: () => {
					navigator.clipboard.writeText(correlationId!);
					toast.success('Correlation ID copied');
				}
			}
		});
	} else {
		toast.error(message);
	}
};
