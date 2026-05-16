<script lang="ts">
	import { onMount, onDestroy } from 'svelte';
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
	import { Button } from '$lib/components/ui/button';
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Input } from '$lib/components/ui/input';
	import { Label } from '$lib/components/ui/label';
	import { ExternalLink, Trash2, Copy, Check } from 'lucide-svelte';
	import type { components } from '$lib/types/generated';

	const POLLING_INTERVAL = 10000;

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
	let redeployError = $state('');
	let actionSuccess = $state('');
	let copiedKey = $state<string | null>(null);
	let pollingIntervalId: ReturnType<typeof setInterval> | null = null;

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

	const pollAppStatus = async () => {
		const token = getAccessToken();
		const appId = $page.params.id;
		if (!token || !appId) {
			if (pollingIntervalId) clearInterval(pollingIntervalId);
			return;
		}

		try {
			const appDetails = await getAppDetails(token, appId);
			details = appDetails;

			const status = appDetails.deployment.status?.toUpperCase();
			if (
				status === 'SUCCESS' ||
				status === 'FAILED' ||
				status === 'COMPLETED' ||
				status === 'ERROR'
			) {
				if (pollingIntervalId) clearInterval(pollingIntervalId);
				pollingIntervalId = null;
				redeploying = false; // Also stop the loading spinner
			}
		} catch (err) {
			if (pollingIntervalId) clearInterval(pollingIntervalId);
			pollingIntervalId = null;
			redeploying = false;
			redeployError = 'Failed to poll deployment status.';
		}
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

	onDestroy(() => {
		if (pollingIntervalId) {
			clearInterval(pollingIntervalId);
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
		redeployError = '';
		actionSuccess = '';
		try {
			const deployment = await redeployApp(token, appId);
			actionSuccess = `Redeploy triggered (${deployment.status})`;
			await loadDetails();

			if (pollingIntervalId) clearInterval(pollingIntervalId);
			pollingIntervalId = setInterval(pollAppStatus, POLLING_INTERVAL);
		} catch (err) {
			redeployError = err instanceof ApiError ? err.message : 'Redeploy failed';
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

	const copyToClipboard = (text: string, key: string) => {
		navigator.clipboard.writeText(text);
		copiedKey = key;
		setTimeout(() => {
			copiedKey = null;
		}, 2000);
	};

	const getStatusColor = (status: string) => {
		const lower = status?.toLowerCase() || '';
		if (lower.includes('success') || lower.includes('completed'))
			return 'bg-green-100 text-green-800';
		if (lower.includes('failed') || lower.includes('error')) return 'bg-red-100 text-red-800';
		if (lower.includes('pending') || lower.includes('in_progress') || lower.includes('building'))
			return 'bg-blue-100 text-blue-800';
		return 'bg-gray-100 text-gray-800';
	};
</script>

<div class="max-w-6xl mx-auto">
	{#if loading}
		<div class="flex items-center justify-center py-12">
			<p class="text-lg text-slate-600">Loading app details...</p>
		</div>
	{:else if error}
		<Card class="border-red-200 bg-red-50">
			<CardContent class="pt-6">
				<p class="text-red-700 font-medium">{error}</p>
			</CardContent>
		</Card>
	{:else if details}
		<!-- App Info Card -->
		<Card class="mb-6">
			<CardHeader>
				<div class="flex items-start justify-between">
					<div>
						<CardTitle class="text-3xl">{details.app.appName}</CardTitle>
						<CardDescription>App ID: {details.app.id}</CardDescription>
					</div>
					<span
						class="px-3 py-1 rounded-full text-sm font-semibold {getStatusColor(
							details.app.status
						)}"
					>
						{details.app.status}
					</span>
				</div>
			</CardHeader>
			<CardContent class="space-y-4">
				{#if details.app.url}
					<div>
						<Label class="text-sm text-slate-600">Application URL</Label>
						<div class="flex items-center gap-2 mt-2">
							<a
								href={details.app.url || ''}
								target="_blank"
								rel="noopener noreferrer"
								class="flex items-center gap-2 text-primary hover:underline font-medium"
							>
								{details.app.url}
								<ExternalLink class="w-4 h-4" />
							</a>
						</div>
					</div>
				{/if}

				<div class="grid grid-cols-2 gap-4 pt-4">
					<div>
						<Label class="text-sm text-slate-600">Created</Label>
						<p class="font-mono text-sm mt-1">
							{new Date(details.app.updatedAt).toLocaleString()}
						</p>
					</div>
					<div>
						<Label class="text-sm text-slate-600">Last Updated</Label>
						<p class="font-mono text-sm mt-1">
							{new Date(details.app.updatedAt).toLocaleString()}
						</p>
					</div>
				</div>
			</CardContent>
		</Card>

		<!-- Deployment Info Card -->
		<Card class="mb-6">
			<CardHeader>
				<div class="flex items-center justify-between">
					<CardTitle>Latest Deployment</CardTitle>
					<span
						class="px-3 py-1 rounded-full text-sm font-semibold {getStatusColor(
							details.deployment.status
						)}"
					>
						{details.deployment.status}
					</span>
				</div>
			</CardHeader>
			<CardContent class="space-y-4">
				<div class="grid grid-cols-2 gap-4">
					<div>
						<Label class="text-sm text-slate-600">Commit SHA</Label>
						<div class="flex items-center gap-2 mt-1">
							<code class="text-xs bg-slate-100 px-2 py-1 rounded font-mono">
								{details.deployment.commitSha?.substring(0, 8) || 'N/A'}
							</code>
							{#if details.deployment.commitSha}
								<button
									onclick={() => copyToClipboard(details?.deployment.commitSha || '', 'commit')}
									class="p-1 hover:bg-slate-200 rounded"
									title="Copy full SHA"
								>
									{#if copiedKey === 'commit'}
										<Check class="w-4 h-4 text-green-600" />
									{:else}
										<Copy class="w-4 h-4 text-slate-500" />
									{/if}
								</button>
							{/if}
						</div>
					</div>
					<div>
						<Label class="text-sm text-slate-600">Triggered By</Label>
						<p class="font-medium mt-1">{details.deployment.triggeredBy || 'N/A'}</p>
					</div>
				</div>
			</CardContent>
		</Card>

		<!-- Environment Variables Card -->
		<Card class="mb-6">
			<CardHeader>
				<CardTitle>Environment Variables</CardTitle>
			</CardHeader>
			<CardContent class="space-y-4">
				{#if envVars.length === 0}
					<p class="text-slate-500 text-sm">No environment variables configured.</p>
				{:else}
					<div class="space-y-2">
						{#each envVars as envVar, index (`${envVar.name}-${index}`)}
							<div class="flex items-center justify-between bg-slate-50 p-3 rounded-lg">
								<div class="flex-1 min-w-0">
									<code class="text-sm font-mono text-slate-700">{envVar.name}</code>
									<span class="text-slate-400 mx-2">=</span>
									<code class="text-sm font-mono text-slate-600">{envVar.value}</code>
								</div>
								<Button
									variant="ghost"
									size="sm"
									onclick={() => onDeleteEnvVar(envVar.name)}
									disabled={deletingEnvVarName === envVar.name ||
										deleting ||
										redeploying ||
										savingEnvVar}
									class="ml-2"
								>
									<Trash2 class="w-4 h-4" />
								</Button>
							</div>
						{/each}
					</div>
				{/if}

				<div class="border-t pt-4 mt-4 space-y-3">
					<Label for="env-name" class="text-sm text-slate-600">Add New Variable</Label>
					<div class="grid grid-cols-3 gap-2">
						<Input
							id="env-name"
							placeholder="Variable name"
							bind:value={newEnvVarName}
							disabled={savingEnvVar || deleting || redeploying}
						/>
						<Input
							placeholder="Value"
							bind:value={newEnvVarValue}
							disabled={savingEnvVar || deleting || redeploying}
						/>
						<Button onclick={onAddEnvVar} disabled={savingEnvVar || deleting || redeploying}>
							{savingEnvVar ? 'Saving...' : 'Add'}
						</Button>
					</div>
				</div>
			</CardContent>
		</Card>

		<!-- Actions Card -->
		<Card>
			<CardHeader>
				<CardTitle>Actions</CardTitle>
			</CardHeader>
			<CardContent class="flex gap-3">
				<Button
					onclick={onRedeploy}
					disabled={redeploying || deleting}
					class="bg-blue-600 hover:bg-blue-700"
				>
					{redeploying ? 'Redeploying...' : 'Redeploy'}
				</Button>
				<Button onclick={onDelete} disabled={deleting || redeploying} variant="destructive">
					{deleting ? 'Deleting...' : 'Delete App'}
				</Button>
			</CardContent>
			{#if redeployError}
				<div class="p-4 pt-0 text-red-600 text-sm font-medium">{redeployError}</div>
			{/if}
		</Card>

		{#if actionSuccess}
			<div class="mt-6 p-4 bg-green-50 border border-green-200 rounded-lg">
				<p class="text-green-700 font-medium">{actionSuccess}</p>
			</div>
		{/if}
	{/if}
</div>
