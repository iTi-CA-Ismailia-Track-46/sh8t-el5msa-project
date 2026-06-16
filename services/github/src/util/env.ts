export const CORRELATION_ID_HEADER = 'x-correlation-id';
export const REQUEST_ID_HEADER = 'x-request-id';
export const SERVICE_NAME = 'github-apps-webhook';
export const LOG_FORMAT = (
	process.env.LOG_FORMAT ?? (process.env.NODE_ENV === 'production' ? 'json' : 'pretty')
).toLowerCase();
export const GITHUB_WEBHOOK_SECRET = String(process.env.GITHUB_WEBHOOK_SECRET);
export const DEPLOY_TARGET_URL =
	process.env.DEPLOY_TARGET_URL || 'http://localhost:8080/internal/apps/deploy';
export const GITHUB_APP_ID = String(process.env.GITHUB_APP_ID);
export const GITHUB_PRIVATE_KEY_PATH = process.env.GITHUB_PRIVATE_KEY_PATH!;
export const GITHUB_OWNER = process.env.GITHUB_OWNER;
export const GITHUB_REPO = process.env.GITHUB_REPO;
export const GITHUB_INTERNAL_APP_ID = String(process.env.GITHUB_INTERNAL_APP_ID);
export const GITHUB_INTERNAL_PRIVATE_KEY_PATH = process.env.GITHUB_INTERNAL_PRIVATE_KEY_PATH!;
export const GITHUB_INTERNAL_WEBHOOK_SECRET = String(process.env.GITHUB_INTERNAL_WEBHOOK_SECRET);
