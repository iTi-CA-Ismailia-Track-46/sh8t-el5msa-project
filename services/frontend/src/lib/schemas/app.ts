import { z } from 'zod';

// Helper to handle HTML form empty strings gracefully
const emptyToUndefined = (v: unknown) => (v === '' ? undefined : v);

export const createAppSchema = z
	.object({
		appName: z
			.string()
			.min(1, 'Application name is required')
			.max(63, 'Application name must be less than 63 characters')
			.regex(
				/^[a-z0-9]([-a-z0-9]*[a-z0-9])?$/,
				'Must consist of lower case alphanumeric characters or "-", and must start and end with an alphanumeric character'
			),
		appType: z.enum(['SERVER', 'STATIC', 'DOCKER_IMAGE']),

		repoUrl: z.preprocess(emptyToUndefined, z.url('Invalid URL').optional()),
		branch: z.preprocess(emptyToUndefined, z.string().optional()),

		rootDirectory: z.preprocess(emptyToUndefined, z.string().default('.')),
		envVars: z
			.array(
				z.object({
					name: z.string().min(1, 'Name is required'),
					value: z.string()
				})
			)
			.default([]),

		// Safely coerce port empty strings to undefined to trigger the default
		port: z.preprocess(
			(v) => (v === '' || v === null ? undefined : Number(v)),
			z.number().positive('Port must be positive').default(3000)
		),

		dockerfilePath: z.preprocess(emptyToUndefined, z.string().default('Dockerfile')),
		buildCommand: z.preprocess(emptyToUndefined, z.string().default('npm run build')),
		outputDir: z.preprocess(emptyToUndefined, z.string().default('dist')),
		imageRef: z.preprocess(emptyToUndefined, z.string().optional())
	})
	.superRefine((data, ctx) => {
		if (data.appType === 'SERVER' || data.appType === 'STATIC') {
			if (!data.repoUrl) {
				ctx.addIssue({
					code: 'custom',
					message: 'Repository URL is required',
					path: ['repoUrl']
				});
			}
			if (!data.branch) {
				ctx.addIssue({
					code: 'custom',
					message: 'Branch is required',
					path: ['branch']
				});
			}
		}

		if (data.appType === 'DOCKER_IMAGE' && !data.imageRef) {
			ctx.addIssue({
				code: 'custom',
				message: 'Image reference is required',
				path: ['imageRef']
			});
		}
	});

export type CreateAppValues = z.infer<typeof createAppSchema>;
