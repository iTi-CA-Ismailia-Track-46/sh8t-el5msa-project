import { z } from 'zod';

export const createAppSchema = z.object({
	appName: z
		.string()
		.min(1, 'Application name is required')
		.max(63, 'Application name must be less than 63 characters')
		.regex(
			/^[a-z0-9]([-a-z0-9]*[a-z0-9])?$/,
			'Must consist of lower case alphanumeric characters or "-", and must start and end with an alphanumeric character'
		),
	repoUrl: z
		.string()
		.min(1, 'Repository URL is required')
		.url('Invalid URL')
		.regex(/https:?\/\/github\.com\/.*/, 'Must be a GitHub repository URL'),
	branch: z.string().min(1, 'Branch is required'),
	appType: z.enum(['SERVER', 'STATIC']),
	rootDirectory: z.preprocess(
		(v) => (v === '' ? undefined : v),
		z.string().min(1, 'Root directory is required').default('.')
	),
	envVars: z.array(
		z.object({
			name: z.string().min(1, 'Name is required'),
			value: z.string()
		})
	),
	port: z.preprocess(
		(v) => (v === '' || v === null ? undefined : v),
		z.coerce.number().positive('Port must be positive').default(3000)
	),
	dockerfilePath: z.preprocess(
		(v) => (v === '' ? undefined : v),
		z.string().min(1, 'Dockerfile path is required').default('Dockerfile')
	),
	buildCommand: z.preprocess(
		(v) => (v === '' ? undefined : v),
		z.string().min(1, 'Build command is required').default('npm run build')
	),
	outputDir: z.preprocess(
		(v) => (v === '' ? undefined : v),
		z.string().min(1, 'Output directory is required').default('dist')
	)
});

export type CreateAppValues = z.infer<typeof createAppSchema>;
