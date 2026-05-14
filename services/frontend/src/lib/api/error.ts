import type { ApiProblemDetail } from '$lib/types/api';

export class ApiError extends Error {
	status: number;
	detail: ApiProblemDetail | { message: string };

	constructor(status: number, detail: ApiProblemDetail | { message: string }) {
		super(
			(detail as ApiProblemDetail).detail ??
				(detail as { message?: string }).message ??
				'Unexpected API error'
		);
		this.status = status;
		this.detail = detail;
	}
}
