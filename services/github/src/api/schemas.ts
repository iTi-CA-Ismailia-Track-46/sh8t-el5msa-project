import { z } from '@hono/zod-openapi';

export const SuccessResponseSchema = z.object({
	success: z.boolean().openapi({ example: true })
});

export const ErrorResponseSchema = z.object({
	error: z.string()
});

export const VerifyRepoRequestSchema = z.object({
	repoUrl: z.url(),
	branch: z.string().optional().default('main')
});

export const VerifyRepoResponseSchema = SuccessResponseSchema.extend({
	commitSha: z.string(),
	commitMessage: z.string(),
	authorName: z.string().optional(),
	authorAvatarUrl: z.url().optional()
});

export const GetRepositoriesResponseSchema = SuccessResponseSchema.extend({
	repositories: z.array(
		z.object({
			repoUrl: z.url(),
			branch: z.string(),
			pushedAt: z.iso.datetime().nullable()
		})
	)
});

export const GetUserResponseSchema = SuccessResponseSchema.extend({
	user: z.object({
		name: z.string(),
		avatarUrl: z.url(),
		type: z.string()
	})
});

export const GetTokenRequestSchema = z.object({
	repoUrl: z.url()
});

export const GetTokenResponseSchema = SuccessResponseSchema.extend({
	token: z.string(),
	expiresAt: z.iso.datetime()
});
