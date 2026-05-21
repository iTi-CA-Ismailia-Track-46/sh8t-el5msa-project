import { browser } from '$app/environment';
import type { UserJwtDTO } from '$lib/types/api';

const USER_STORAGE_KEY = 'sh8t_el5msa_user';

class UserState {
	user = $state<UserJwtDTO | null>(null);

	constructor() {
		if (browser) {
			const stored = localStorage.getItem(USER_STORAGE_KEY);
			if (stored) {
				try {
					this.user = JSON.parse(stored);
				} catch {
					localStorage.removeItem(USER_STORAGE_KEY);
				}
			}
		}
	}

	setUser(user: UserJwtDTO | null) {
		this.user = user;
		if (browser) {
			if (user) {
				localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(user));
			} else {
				localStorage.removeItem(USER_STORAGE_KEY);
			}
		}
	}
}

export const authUser = new UserState();
