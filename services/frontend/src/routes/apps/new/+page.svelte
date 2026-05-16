<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { createApp } from '$lib/api/apps';
	import { ApiError } from '$lib/api/error';
	import { redirectIfAnonymous } from '$lib/auth/guards';
	import { getAccessToken } from '$lib/auth/token';

	let form = $state<{
		appName: string;
		repoUrl: string;
		branch: string;
		appType: 'SERVER' | 'STATIC';
		port: number;
		envVars: { name: string; value: string }[];
	}>({
		appName: '',
		repoUrl: '',
		branch: 'main',
		appType: 'SERVER',
		port: 3000,
		envVars: []
	});

	let loading = $state(false);
	let error = $state('');
	let success = $state('');

	onMount(async () => {
		await redirectIfAnonymous();
	});

	const addEnvVar = () => {
		form.envVars = [...form.envVars, { name: '', value: '' }];
	};

	const removeEnvVar = (index: number) => {
		form.envVars = form.envVars.filter((_, i) => i !== index);
	};

	const updateEnvVar = (index: number, key: 'name' | 'value', value: string) => {
		form.envVars = form.envVars.map((envVar, i) =>
			i === index ? { ...envVar, [key]: value } : envVar
		);
	};

	const submit = async (event: SubmitEvent) => {
		event.preventDefault();
		loading = true;
		error = '';
		success = '';

		const token = getAccessToken();
		if (!token) {
			loading = false;
			await goto(resolve('/login'));
			return;
		}

		try {
			const response = await createApp(token, {
				appName: form.appName,
				repoUrl: form.repoUrl,
				branch: form.branch,
				appType: form.appType,
				port: Number(form.port),
				envVars: form.envVars
			});
			success = `App created. Initial deployment: ${response.deployment.initialStatus}`;
			await goto(resolve('/apps/[id]', { id: String(response.app.id) }));
		} catch (err) {
			if (err instanceof ApiError) {
				error = err.message;
			} else {
				error = 'Failed to create app';
			}
		} finally {
			loading = false;
		}
	};
</script>

<section class="card">
	<h1>Register App</h1>
	<form onsubmit={submit}>
		<div>
			<label for="appName">App name</label>
			<input id="appName" bind:value={form.appName} required />
		</div>
		<div>
			<label for="repoUrl">Repository URL</label>
			<input
				id="repoUrl"
				bind:value={form.repoUrl}
				placeholder="https://github.com/org/repo"
				required
			/>
		</div>
		<div>
			<label for="branch">Branch</label>
			<input id="branch" bind:value={form.branch} required />
		</div>
		<div>
			<label for="appType">App type</label>
			<select id="appType" bind:value={form.appType}>
				<option value="SERVER">SERVER</option>
				<option value="STATIC">STATIC</option>
			</select>
		</div>
		<div>
			<label for="port">Port</label>
			<input id="port" type="number" min="1" bind:value={form.port} required />
		</div>

		<div class="card">
			<div class="row" style="justify-content: space-between; align-items: center;">
				<strong>Environment variables</strong>
				<button type="button" class="secondary" onclick={addEnvVar}>Add variable</button>
			</div>
			{#each form.envVars as envVar, index (`${envVar.name}-${index}`)}
				<div class="row" style="margin-top: 0.75rem;">
					<input
						placeholder="NAME"
						value={envVar.name}
						oninput={(e) => updateEnvVar(index, 'name', (e.target as HTMLInputElement).value)}
					/>
					<input
						placeholder="value"
						value={envVar.value}
						oninput={(e) => updateEnvVar(index, 'value', (e.target as HTMLInputElement).value)}
					/>
					<button type="button" class="danger" onclick={() => removeEnvVar(index)}>Remove</button>
				</div>
			{/each}
		</div>

		{#if error}
			<p class="error">{error}</p>
		{/if}
		{#if success}
			<p>{success}</p>
		{/if}

		<button type="submit" disabled={loading}>
			{loading ? 'Creating...' : 'Create app'}
		</button>
	</form>
</section>
