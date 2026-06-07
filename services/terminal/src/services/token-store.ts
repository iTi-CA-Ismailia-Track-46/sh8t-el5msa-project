import { logger } from '../util/logger';

class TokenStore {
	private usedTokens = new Set<string>();

	public addToken(token: string) {
		this.usedTokens.add(token);
		logger.debug({ tokenCount: this.usedTokens.size }, 'Token added to used tokens store');
	}

	public isTokenUsed(token: string): boolean {
		return this.usedTokens.has(token);
	}

	public startClearTokensCron() {
		logger.info('Starting token store cleanup cron (90s interval)');
		setInterval(() => {
			const count = this.usedTokens.size;
			this.usedTokens.clear();
			if (count > 0) {
				logger.info({ clearedCount: count }, 'Used tokens store cleared');
			}
		}, 90 * 1000);
	}
}

export const tokenStore = new TokenStore();
