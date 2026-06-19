import type { ZodError } from 'zod';
import { z } from 'zod';

const EnvSchema = z.object({
	CORRELATION_ID_HEADER: z.string().default('x-correlation-id'),
	PORT: z.coerce.number().default(3001),
	REQUEST_ID_HEADER: z.string().default('x-request-id'),
	SERVICE_NAME: z.string().default('github-apps-webhook'),
	LOG_FORMAT: z.string().default(process.env.NODE_ENV === 'production' ? 'json' : 'pretty'),
	GITHUB_WEBHOOK_SECRET: z.string(),
	DEPLOY_TARGET_URL: z.url().default('http://localhost:8080/internal/apps/deploy'),
	GITHUB_APP_ID: z.string(),
	GITHUB_PRIVATE_KEY_PATH: z.string(),
	GITHUB_OWNER: z.string(),
	GITHUB_REPO: z.string(),
	GITHUB_INTERNAL_APP_ID: z.string(),
	GITHUB_INTERNAL_PRIVATE_KEY_PATH: z.string(),
	GITHUB_INTERNAL_WEBHOOK_SECRET: z.string()
});

export type env = z.infer<typeof EnvSchema>;

let env: env;

try {
	env = EnvSchema.parse(process.env);
} catch (e) {
	console.log(process.env);
	const error = e as ZodError;
	console.error('Invalid Env:');
	console.error(z.treeifyError(error));
	process.exit(1);
}

export default env;
