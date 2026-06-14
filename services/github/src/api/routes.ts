import { createRoute } from '@hono/zod-openapi';
import { z } from 'zod';
import {
	VerifyRepoRequestSchema,
	VerifyRepoResponseSchema,
	ErrorResponseSchema,
	GetRepositoriesResponseSchema,
	GetUserResponseSchema,
	GetTokenRequestSchema,
	GetTokenResponseSchema,
	ReportIssueRequestSchema,
	ReportIssueResponseSchema
} from './schemas';

export const verifyRepo = createRoute({
	method: 'post',
	summary: 'Verify repo ownership',
	path: '/github/verify',
	request: {
		body: {
			content: {
				'application/json': {
					schema: VerifyRepoRequestSchema
				}
			}
		}
	},
	responses: {
		200: {
			description: 'Repository verified successfully',
			content: {
				'application/json': {
					schema: VerifyRepoResponseSchema
				}
			}
		},
		400: {
			description: 'Bad request',
			content: {
				'application/json': {
					schema: ErrorResponseSchema
				}
			}
		},
		403: {
			description: 'Forbidden',
			content: {
				'application/json': {
					schema: ErrorResponseSchema
				}
			}
		},
		500: {
			description: 'Internal Server Error',
			content: {
				'application/json': {
					schema: ErrorResponseSchema
				}
			}
		}
	}
});

export const getRepositories = createRoute({
	method: 'get',
	summary: 'Get user repositories',
	path: '/github/repositories',
	request: {
		query: z.object({
			installationId: z.string()
		})
	},
	responses: {
		200: {
			description: 'Repositories fetched successfully',
			content: {
				'application/json': {
					schema: GetRepositoriesResponseSchema
				}
			}
		},
		400: {
			description: 'Bad request',
			content: {
				'application/json': {
					schema: ErrorResponseSchema
				}
			}
		},
		403: {
			description: 'Forbidden',
			content: {
				'application/json': {
					schema: ErrorResponseSchema
				}
			}
		},
		500: {
			description: 'Internal Server Error',
			content: {
				'application/json': {
					schema: ErrorResponseSchema
				}
			}
		}
	}
});

export const getUser = createRoute({
	method: 'get',
	summary: 'Get GitHub user details',
	path: '/github/user',
	request: {
		query: z.object({
			installationId: z.string()
		})
	},
	responses: {
		200: {
			description: 'User data fetched successfully',
			content: {
				'application/json': {
					schema: GetUserResponseSchema
				}
			}
		},
		400: {
			description: 'Bad request',
			content: {
				'application/json': {
					schema: ErrorResponseSchema
				}
			}
		},
		404: {
			description: 'Not Found',
			content: {
				'application/json': {
					schema: ErrorResponseSchema
				}
			}
		},
		500: {
			description: 'Internal Server Error',
			content: {
				'application/json': {
					schema: ErrorResponseSchema
				}
			}
		}
	}
});

export const getToken = createRoute({
	method: 'post',
	summary: 'Get GitHub token',
	path: '/github/token',
	request: {
		body: {
			content: {
				'application/json': {
					schema: GetTokenRequestSchema
				}
			}
		}
	},
	responses: {
		200: {
			description: 'Token generated successfully',
			content: {
				'application/json': {
					schema: GetTokenResponseSchema
				}
			}
		},
		400: {
			description: 'Bad request',
			content: {
				'application/json': {
					schema: ErrorResponseSchema
				}
			}
		},
		403: {
			description: 'Forbidden',
			content: {
				'application/json': {
					schema: ErrorResponseSchema
				}
			}
		},
		500: {
			description: 'Internal Server Error',
			content: {
				'application/json': {
					schema: ErrorResponseSchema
				}
			}
		}
	}
});

export const reportIssue = createRoute({
	method: 'post',
	summary: 'Report GitHub Issue',
	path: '/github/report',
	request: {
		body: {
			content: {
				'application/json': {
					schema: ReportIssueRequestSchema
				}
			}
		}
	},
	responses: {
		200: {
			description: 'Issue reported successfully',
			content: {
				'application/json': {
					schema: ReportIssueResponseSchema
				}
			}
		},
		400: {
			description: 'Bad request',
			content: {
				'application/json': {
					schema: ErrorResponseSchema
				}
			}
		},
		500: {
			description: 'Internal Server Error',
			content: {
				'application/json': {
					schema: ErrorResponseSchema
				}
			}
		}
	}
});

export type VerifyRepoRoute = typeof verifyRepo;

export type GetRepositoriesRoute = typeof getRepositories;

export type GetUserRoute = typeof getUser;

export type GetTokenRoute = typeof getToken;

export type ReportIssueRoute = typeof reportIssue;
