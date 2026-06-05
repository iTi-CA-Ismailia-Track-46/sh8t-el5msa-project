class TokenStore {
  private usedTokens = new Set<string>();

  public addToken(token: string) {
    this.usedTokens.add(token);
  }

  public isTokenUsed(token: string): boolean {
    return this.usedTokens.has(token);
  }

  public startClearTokensCron() {
    setInterval(() => this.usedTokens.clear(), 90 * 1000);
  }
}

export const tokenStore = new TokenStore();
