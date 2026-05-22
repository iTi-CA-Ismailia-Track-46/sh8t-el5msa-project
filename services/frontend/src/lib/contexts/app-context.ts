import { getContext, setContext } from 'svelte';
import type { Writable } from 'svelte/store';
import type { components } from '$lib/types/generated';

export type AppContext = {
	details: Writable<components['schemas']['AppDetailsDto'] | null>;
	refresh: () => Promise<components['schemas']['AppDetailsDto'] | null>;
};

const appContextKey = Symbol('app-context');

export const setAppContext = (context: AppContext) => {
	setContext(appContextKey, context);
};

export const getAppContext = () => {
	return getContext<AppContext | undefined>(appContextKey);
};
