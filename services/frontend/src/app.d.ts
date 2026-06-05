import type { Client } from 'openapi-fetch';
import type { paths } from '$lib/types/generated';
import type { AdapterPlatform } from '@eslym/sveltekit-adapter-bun';

// See https://svelte.dev/docs/kit/types#app.d.ts
// for information about these interfaces
declare global {
	namespace App {
		// interface Error {}
		interface Locals {
			token: string | null;
			api: Client<paths>;
		}
		// interface PageData {}
		// interface PageState {}

		interface Platform extends AdapterPlatform {}
	}
}

export {};
