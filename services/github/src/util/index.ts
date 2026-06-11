export const normalizeRepoUrl = (cloneUrl: string): string =>
	cloneUrl.replace(/\.git$/, '').replace(/\/$/, '');
