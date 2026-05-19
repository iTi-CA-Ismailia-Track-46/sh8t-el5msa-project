<script lang="ts">
	import { onMount, onDestroy } from 'svelte';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { page } from '$app/state';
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
	import { ExternalLink, Trash2, Copy, Check, GitBranch, History, Terminal } from 'lucide-svelte';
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
		const appId = page.params.id;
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
		const appId = page.params.id;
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
		const appId = page.params.id;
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
		const appId = page.params.id;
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
		const appId = page.params.id;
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
		const appId = page.params.id;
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

<div class="mx-auto max-w-6xl">
	{#if loading}
		<div class="flex items-center justify-center py-12">
			<p class="text-lg text-slate-600">Loading app details...</p>
		</div>
	{:else if error}
		<Card class="border-red-200 bg-red-50">
			<CardContent class="pt-6">
				<p class="font-medium text-red-700">{error}</p>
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
						class="rounded-full px-3 py-1 text-sm font-semibold {getStatusColor(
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
						<div class="mt-2 flex items-center gap-2">
							<a
								href={details.app.url || ''}
								target="_blank"
								rel="noopener noreferrer"
								class="flex items-center gap-2 font-medium text-primary hover:underline"
							>
								{details.app.url}
								<ExternalLink class="h-4 w-4" />
							</a>
						</div>
					</div>
				{/if}

				<div>
					<Label class="text-sm text-slate-600">Source Repository</Label>
					<div class="mt-2 flex items-center gap-2">
						<a
							href={details.app.repoUrl}
							target="_blank"
							rel="noopener noreferrer"
							class="flex items-center gap-2 font-medium text-primary hover:underline"
						>
							<ExternalLink class="h-4 w-4" />
							{details.app.repoUrl.replace('https://github.com/', '')}
						</a>
						<div class="flex items-center gap-1 text-sm text-slate-400">
							<GitBranch class="h-4 w-4" />
							{details.app.branch}
						</div>
					</div>
				</div>

				<div class="grid grid-cols-2 gap-4 pt-4">
					<div>
						<Label class="text-sm text-slate-600">Created</Label>
						<p class="mt-1 font-mono text-sm">
							{new Date(details.app.createdAt).toLocaleString()}
						</p>
					</div>
					<div>
						<Label class="text-sm text-slate-600">Last Updated</Label>
						<p class="mt-1 font-mono text-sm">
							{new Date(details.app.updatedAt).toLocaleString()}
						</p>
					</div>
				</div>
			</CardContent>
		</Card>

		<Card class="mb-6">
			<CardHeader>
				<div class="flex items-center justify-between">
					<div class="flex items-center gap-4">
						<CardTitle>Latest Deployment</CardTitle>
						<Button
							variant="outline"
							size="sm"
							onclick={() => goto(resolve(`/apps/${page.params.id}/deployments`))}
						>
							<History class="mr-2 h-4 w-4" />
							View History
						</Button>
						<Button
							variant="outline"
							size="sm"
							onclick={() => goto(resolve(`/apps/${page.params.id}/logs`))}
						>
							<ExternalLink class="mr-2 h-4 w-4" />
							Runtime Logs
						</Button>
						<Button
							variant="outline"
							size="sm"
							onclick={() =>
								goto(resolve(`/apps/${page.params.id}/deployments/${details?.deployment.id}/logs`))}
						>
							<Terminal class="mr-2 h-4 w-4" />
							Deployment Logs
						</Button>
					</div>
					<span
						class="rounded-full px-3 py-1 text-sm font-semibold {getStatusColor(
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
						<div class="mt-1 flex items-center gap-2">
							<code class="rounded bg-slate-100 px-2 py-1 font-mono text-xs">
								{details.deployment.commitSha?.substring(0, 8) || 'N/A'}
							</code>
							{#if details.deployment.commitSha}
								<button
									onclick={() => copyToClipboard(details?.deployment.commitSha || '', 'commit')}
									class="rounded p-1 hover:bg-slate-200"
									title="Copy full SHA"
								>
									{#if copiedKey === 'commit'}
										<Check class="h-4 w-4 text-green-600" />
									{:else}
										<Copy class="h-4 w-4 text-slate-500" />
									{/if}
								</button>
							{/if}
						</div>
					</div>
					<div>
						<Label class="text-sm text-slate-600">Triggered By</Label>
						<p class="mt-1 font-medium">{details.deployment.triggeredBy || 'N/A'}</p>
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
					<p class="text-sm text-slate-500">No environment variables configured.</p>
				{:else}
					<div class="space-y-2">
						{#each envVars as envVar, index (`${envVar.name}-${index}`)}
							<div class="flex items-center justify-between rounded-lg bg-slate-50 p-3">
								<div class="min-w-0 flex-1">
									<code class="font-mono text-sm text-slate-700">{envVar.name}</code>
									<span class="mx-2 text-slate-400">=</span>
									<code class="font-mono text-sm text-slate-600">{envVar.value}</code>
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
									<Trash2 class="h-4 w-4" />
								</Button>
							</div>
						{/each}
					</div>
				{/if}

				<div class="mt-4 space-y-3 border-t pt-4">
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
				<div class="p-4 pt-0 text-sm font-medium text-red-600">{redeployError}</div>
			{/if}
		</Card>

		{#if actionSuccess}
			<div class="mt-6 rounded-lg border border-green-200 bg-green-50 p-4">
				<p class="font-medium text-green-700">{actionSuccess}</p>
			</div>
		{/if}
	{/if}
</div>
