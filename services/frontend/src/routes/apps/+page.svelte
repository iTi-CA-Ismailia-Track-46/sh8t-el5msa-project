<script lang="ts">
	import { onMount } from 'svelte';
	import { resolve } from '$app/paths';
	import { getApps } from '$lib/api/apps';
	import { ApiError } from '$lib/api/error';
	import { redirectIfAnonymous } from '$lib/auth/guards';
	import { getAccessToken } from '$lib/auth/token';
	import type { components } from '$lib/types/generated';

	let apps = $state<components['schemas']['AppDto'][]>([]);
	let loading = $state(true);
	let error = $state('');

	onMount(async () => {
		const allowed = await redirectIfAnonymous();
		if (!allowed) return;

		const token = getAccessToken();
		if (!token) return;

		try {
			apps = await getApps(token);
		} catch (err) {
			if (err instanceof ApiError) {
				error = err.message;
			} else {
				error = 'Failed to load apps';
			}
		} finally {
			loading = false;
		}
	});
</script>

<section>
	<div class="row" style="justify-content: space-between; align-items: center;">
		<h1>Apps</h1>
		<a href={resolve('/apps/new')}>Register App</a>
	</div>

	{#if loading}
		<p>Loading apps...</p>
	{:else if error}
		<p class="error">{error}</p>
	{:else if apps.length === 0}
		<div class="card">
			<p>No apps yet.</p>
		</div>
	{:else}
		{#each apps as app (app.id)}
			<a href={resolve('/apps/[id]', { id: String(app.id) })}>
				<article class="card">
					<h2>{app.appName}</h2>
					<p><span class="status">{app.status}</span></p>
					{#if app.url}
						<p>{app.url}</p>
					{/if}
				</article>
			</a>
		{/each}
	{/if}
</section>
