<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { page } from '$app/stores';
	import {
		deleteApp,
		deleteAppEnvVar,
		getAppDetails,
		getAppEnvVars,
		redeployApp,
		setAppEnvVar
	} from '$lib/api/apps';
	import { ApiError } from '$lib/api/error';
	import { redirectIfAnonymous } from '$lib/auth/guards';
	import { getAccessToken } from '$lib/auth/token';
	import type { components } from '$lib/types/generated';

	let details = $state<components['schemas']['AppDetailsDto'] | null>(null);
	let envVars = $state<components['schemas']['EnvVarDto'][]>([]);
	let loading = $state(true);
	let redeploying = $state(false);
	let deleting = $state(false);
	let savingEnvVar = $state(false);
	let deletingEnvVarName = $state<string | null>(null);
	let newEnvVarName = $state('');
	let newEnvVarValue = $state('');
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

		const [appDetails, appEnvVars] = await Promise.all([
			getAppDetails(token, appId),
			getAppEnvVars(token, appId)
		]);
		details = appDetails;
		envVars = appEnvVars;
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

	const onAddEnvVar = async () => {
		const token = getAccessToken();
		const appId = $page.params.id;
		const name = newEnvVarName.trim();
		if (!appId) {
			error = 'Missing app id';
			return;
		}
		if (!token) {
			await goto(resolve('/login'));
			return;
		}
		if (!name) {
			error = 'Environment variable name is required';
			return;
		}

		savingEnvVar = true;
		error = '';
		actionSuccess = '';
		try {
			await setAppEnvVar(token, appId, {
				name,
				value: newEnvVarValue
			});
			newEnvVarName = '';
			newEnvVarValue = '';
			await loadDetails();
			actionSuccess = 'Environment variable saved';
		} catch (err) {
			error = err instanceof ApiError ? err.message : 'Failed to save environment variable';
		} finally {
			savingEnvVar = false;
		}
	};

	const onDeleteEnvVar = async (name: string) => {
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

		deletingEnvVarName = name;
		error = '';
		actionSuccess = '';
		try {
			await deleteAppEnvVar(token, appId, name);
			await loadDetails();
			actionSuccess = 'Environment variable removed';
		} catch (err) {
			error = err instanceof ApiError ? err.message : 'Failed to remove environment variable';
		} finally {
			deletingEnvVarName = null;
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

	<section class="card">
		<h2>Environment Variables</h2>
		{#if envVars.length === 0}
			<p>No environment variables configured.</p>
		{:else}
			{#each envVars as envVar, index (`${envVar.name}-${index}`)}
				<div class="row" style="margin-bottom: 0.5rem; align-items: center;">
					<code>{envVar.name}</code>
					<span>=</span>
					<code>{envVar.value}</code>
					<button
						type="button"
						class="danger"
						onclick={() => onDeleteEnvVar(envVar.name)}
						disabled={deletingEnvVarName === envVar.name || deleting || redeploying || savingEnvVar}
					>
						{deletingEnvVarName === envVar.name ? 'Removing...' : 'Remove'}
					</button>
				</div>
			{/each}
		{/if}

		<div class="row" style="margin-top: 0.75rem;">
			<input placeholder="NAME" bind:value={newEnvVarName} />
			<input placeholder="value" bind:value={newEnvVarValue} />
			<button
				type="button"
				class="secondary"
				onclick={onAddEnvVar}
				disabled={savingEnvVar || deleting || redeploying}
			>
				{savingEnvVar ? 'Saving...' : 'Save'}
			</button>
		</div>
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
