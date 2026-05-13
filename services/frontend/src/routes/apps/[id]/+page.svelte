<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { page } from '$app/stores';
	import { deleteApp, getAppDetails, redeployApp } from '$lib/api/apps';
	import { ApiError } from '$lib/api/error';
	import { redirectIfAnonymous } from '$lib/auth/guards';
	import { getAccessToken } from '$lib/auth/token';
	import type { AppDetailsDto } from '$lib/types/api';

	let details = $state<AppDetailsDto | null>(null);
	let loading = $state(true);
	let redeploying = $state(false);
	let deleting = $state(false);
	let error = $state('');
	let actionSuccess = $state('');

	const loadDetails = async () => {
		const token = getAccessToken();
		const appId = $page.params.id;
		if (!appId) {
			error = 'Missing app id';
			return;
		}
		if (!token) {
			await goto(resolve('/login'));
			return;
		}

		details = await getAppDetails(token, appId);
	};

	onMount(async () => {
		const allowed = await redirectIfAnonymous();
		if (!allowed) return;
		try {
			await loadDetails();
		} catch (err) {
			if (err instanceof ApiError) {
				error = err.message;
			} else {
				error = 'Failed to load app details';
			}
		} finally {
			loading = false;
		}
	});

	const onRedeploy = async () => {
		const token = getAccessToken();
		const appId = $page.params.id;
		if (!appId) {
			error = 'Missing app id';
			return;
		}
		if (!token) {
			await goto(resolve('/login'));
			return;
		}

		redeploying = true;
		error = '';
		actionSuccess = '';
		try {
			const deployment = await redeployApp(token, appId);
			actionSuccess = `Redeploy triggered (${deployment.status})`;
			await loadDetails();
		} catch (err) {
			error = err instanceof ApiError ? err.message : 'Redeploy failed';
		} finally {
			redeploying = false;
		}
	};

	const onDelete = async () => {
		if (!confirm('Delete this app permanently?')) {
			return;
		}

		const token = getAccessToken();
		const appId = $page.params.id;
		if (!appId) {
			error = 'Missing app id';
			return;
		}
		if (!token) {
			await goto(resolve('/login'));
			return;
		}

		deleting = true;
		error = '';
		try {
			await deleteApp(token, appId);
			await goto(resolve('/apps'));
		} catch (err) {
			error = err instanceof ApiError ? err.message : 'Delete failed';
		} finally {
			deleting = false;
		}
	};
</script>

{#if loading}
	<p>Loading app details...</p>
{:else if error}
	<p class="error">{error}</p>
{:else if details}
	<section class="card">
		<h1>{details.app.appName}</h1>
		<p>Status: <span class="status">{details.app.status}</span></p>
		{#if details.app.url}
			<p>URL: {details.app.url}</p>
		{/if}
	</section>

	<section class="card">
		<h2>Latest Deployment</h2>
		<p>Status: <span class="status">{details.deployment.status}</span></p>
		<p>Commit: {details.deployment.commitSha}</p>
		<p>Trigger: {details.deployment.triggeredBy}</p>
	</section>

	<section class="row">
		<button class="secondary" onclick={onRedeploy} disabled={redeploying || deleting}>
			{redeploying ? 'Redeploying...' : 'Redeploy'}
		</button>
		<button class="danger" onclick={onDelete} disabled={deleting || redeploying}>
			{deleting ? 'Deleting...' : 'Delete App'}
		</button>
	</section>

	{#if actionSuccess}
		<p>{actionSuccess}</p>
	{/if}
{/if}
