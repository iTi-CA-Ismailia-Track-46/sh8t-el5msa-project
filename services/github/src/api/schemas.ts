import { z } from '@hono/zod-openapi';

export const ErrorResponseSchema = z.object({
	error: z.string()
});

export const VerifyRepoRequestSchema = z.object({
	repoUrl: z.url(),
	branch: z.string().default('main')
});

export const VerifyRepoResponseSchema = z.object({
	commitSha: z.string(),
	commitMessage: z.string(),
	authorName: z.string().optional(),
	authorAvatarUrl: z.url().optional()
});

export const GetRepositoriesResponseSchema = z.object({
	repositories: z.array(
		z.object({
			repoUrl: z.url(),
			branch: z.string(),
			pushedAt: z.iso.datetime().nullable()
		})
	)
});

export const GetUserResponseSchema = z.object({
	user: z.object({
		name: z.string(),
		avatarUrl: z.url(),
		type: z.string()
	})
});

export const GetTokenRequestSchema = z.object({
	repoUrl: z.url()
});

export const GetTokenResponseSchema = z.object({
	token: z.string(),
	expiresAt: z.iso.datetime()
});

export const ReportIssueRequestSchema = z.object({
	title: z.string(),
	description: z.string(),
	userId: z.string()
});

export const ReportIssueResponseSchema = z.object({
	success: z.boolean(),
	issueNumber: z.number()
});
