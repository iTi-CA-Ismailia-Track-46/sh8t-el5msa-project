import { browser } from '$app/environment';
import { goto } from '$app/navigation';
import { resolve } from '$app/paths';
import { getAccessToken } from './token';

export const redirectIfAnonymous = async (): Promise<boolean> => {
	if (!browser) {
		return false;
	}

	if (!getAccessToken()) {
		await goto(resolve('/login'));
		return false;
	}

	return true;
};

export const redirectIfAuthenticated = async (): Promise<boolean> => {
	if (!browser) {
		return false;
	}

	if (getAccessToken()) {
		await goto(resolve('/apps'));
		return true;
	}

	return false;
};
