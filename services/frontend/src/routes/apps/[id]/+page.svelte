<script lang="ts">
	import { onDestroy, onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { page } from '$app/state';
	import { redeployApp, getAppStatus } from '$lib/api/apps';
	import { ApiError } from '$lib/api/error';
	import { redirectIfAnonymous } from '$lib/auth/guards';
	import { getAccessToken } from '$lib/auth/token';
	import { getAppContext } from '$lib/contexts/app-context';
	import { Button } from '$lib/components/ui/button';
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Label } from '$lib/components/ui/label';
	import { Skeleton } from '$lib/components/ui/skeleton';
	import { toast } from 'svelte-sonner';
	import {
		Check,
		Copy,
		ExternalLink,
		GitBranch,
		History,
		RotateCcw,
		Terminal,
		User
	} from 'lucide-svelte';
	import { writable } from 'svelte/store';
	import { getStatusLabel, getTriggerLabel, getAppTypeLabel } from '$lib/utils/enum-mapper';
	import { getRelativeTime } from '$lib/utils/time';

	const appContext = getAppContext();
	const detailsStore = appContext?.details ?? writable(null);
	const refreshDetails = appContext?.refresh ?? (async () => null);

	let loading = $state(true);
	let redeploying = $state(false);
	let copiedKey = $state<string | null>(null);
	let pollingIntervalId: ReturnType<typeof setInterval> | null = null;

	const activeStates = new Set(['BUILDING', 'DEPLOYING']);
	let lastRefreshedActiveStatus: string | null = null;

	const pollAppStatus = async () => {
		const token = getAccessToken();
		const appId = page.params.id;
		if (!token || !appId) return;

		try {
			const status = await getAppStatus(token, appId);
			detailsStore.update((current) => {
				if (!current) return current;

				return {
					...current,
					app: {
						...current.app,
						status: status.app?.status ?? current.app.status,
						url: status.app?.url ?? current.app.url
					},
					deployment: {
						...current.deployment,
						id: status.deployment?.id ?? current.deployment.id,
						status: status.deployment?.status ?? current.deployment.status,
						createdAt: status.deployment?.createdAt ?? current.deployment.createdAt
					}
				};
			});

			const deploymentStatus = status.deployment?.status;
			if (deploymentStatus && activeStates.has(deploymentStatus)) {
				if (lastRefreshedActiveStatus !== deploymentStatus) {
					lastRefreshedActiveStatus = deploymentStatus;
					await refreshDetails();
				}
			} else {
				lastRefreshedActiveStatus = null;
			}
		} catch (err) {
			// Silently fail on polling errors
		}
	};

	onMount(async () => {
		const allowed = await redirectIfAnonymous();
		if (!allowed) return;
		loading = false;

		pollingIntervalId = setInterval(pollAppStatus, 10000);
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
			toast.error('Missing app id');
			return;
		}
		if (!token) {
			await goto(resolve('/login'));
			return;
		}

		redeploying = true;
		try {
			const deployment = await redeployApp(token, appId);
			toast.success(`Redeploy triggered (${getStatusLabel(deployment.status)})`);
			await refreshDetails();
		} catch (err) {
			const message = err instanceof ApiError ? err.message : 'Redeploy failed';
			toast.error(message);
		} finally {
			redeploying = false;
		}
	};

	const copyToClipboard = async (text: string, key: string) => {
		try {
			await navigator.clipboard.writeText(text);
			copiedKey = key;
			toast.success('Copied to clipboard');
			setTimeout(() => {
				copiedKey = null;
			}, 2000);
		} catch (err) {
			const message = err instanceof Error ? err.message : 'Failed to copy';
			toast.error(message);
		}
	};

	const openExternal = (url: string) => {
		if (!url) return;
		if (typeof window !== 'undefined') {
			window.open(url, '_blank', 'noopener,noreferrer');
		}
	};

	const getStatusStyles = (status: string) => {
		const lower = status?.toLowerCase() || '';
		if (lower.includes('success') || lower.includes('running')) {
			return 'bg-emerald-500/10 text-emerald-600 border-emerald-500/20';
		}
		if (lower.includes('failed') || lower.includes('error')) {
			return 'bg-rose-500/10 text-rose-600 border-rose-500/20';
		}
		if (lower.includes('pending') || lower.includes('building')) {
			return 'bg-blue-500/10 text-blue-600 border-blue-500/20';
		}
		return 'bg-muted text-muted-foreground border-border';
	};
</script>

<div class="space-y-6">
	{#if loading || !$detailsStore}
		<div class="grid gap-6 lg:grid-cols-[2fr_1fr]">
			<Card>
				<CardHeader>
					<Skeleton class="h-5 w-28" />
					<Skeleton class="h-4 w-44" />
				</CardHeader>
				<CardContent class="space-y-4">
					<Skeleton class="h-4 w-56" />
					<Skeleton class="h-4 w-40" />
					<Skeleton class="h-4 w-48" />
				</CardContent>
			</Card>
			<Card>
				<CardHeader>
					<Skeleton class="h-5 w-32" />
					<Skeleton class="h-4 w-40" />
				</CardHeader>
				<CardContent class="space-y-4">
					<Skeleton class="h-4 w-32" />
					<Skeleton class="h-9 w-36" />
				</CardContent>
			</Card>
		</div>
	{:else}
		<div class="grid gap-6 lg:grid-cols-[2fr_1fr]">
			<Card class="bg-card/70">
				<CardHeader>
					<CardTitle>Overview</CardTitle>
					<CardDescription>Repository, deployment, and production details.</CardDescription>
				</CardHeader>
				<CardContent class="space-y-6">
					<div class="grid gap-6 sm:grid-cols-2">
						<div class="sm:col-span-2">
							<Label class="text-xs text-muted-foreground">App Type</Label>
							<p class="mt-2 text-sm font-medium">
								{getAppTypeLabel($detailsStore.app.appType)}
							</p>
						</div>
						<div>
							<Label class="text-xs text-muted-foreground">Repository</Label>
							<div class="mt-2 flex items-center gap-2">
								<Button
									variant="link"
									class="h-auto gap-2 p-0 text-sm font-medium"
									onclick={() => openExternal($detailsStore.app.repoUrl)}
								>
									<ExternalLink class="h-4 w-4" />
									{$detailsStore.app.repoUrl.replace('https://github.com/', '')}
								</Button>
								<Button
									variant="ghost"
									size="icon-xs"
									onclick={() => copyToClipboard($detailsStore.app.repoUrl, 'repo')}
									aria-label="Copy repository URL"
								>
									{#if copiedKey === 'repo'}
										<Check class="h-3.5 w-3.5 text-primary" />
									{:else}
										<Copy class="h-3.5 w-3.5 text-muted-foreground" />
									{/if}
								</Button>
							</div>
							<div class="mt-2 flex items-center gap-2 text-xs text-muted-foreground">
								<GitBranch class="h-3.5 w-3.5" />
								{$detailsStore.app.branch}
							</div>
						</div>
						<div>
							<Label class="text-xs text-muted-foreground">Production URL</Label>
							{#if $detailsStore.app.url}
								<div class="mt-2 flex items-center gap-2">
									<Button
										variant="link"
										class="h-auto p-0 text-sm font-medium text-primary"
										onclick={() => openExternal($detailsStore.app.url || '')}
									>
										{$detailsStore.app.url}
									</Button>
									<Button
										variant="ghost"
										size="icon-xs"
										onclick={() => copyToClipboard($detailsStore.app.url || '', 'prod')}
										aria-label="Copy production URL"
									>
										{#if copiedKey === 'prod'}
											<Check class="h-3.5 w-3.5 text-primary" />
										{:else}
											<Copy class="h-3.5 w-3.5 text-muted-foreground" />
										{/if}
									</Button>
								</div>
							{:else}
								<p class="mt-2 text-sm text-muted-foreground">Not available</p>
							{/if}
						</div>
					</div>

					<div class="border-t border-border/50 pt-6">
						<Label class="text-xs text-muted-foreground">Latest Commit</Label>
						<div class="mt-3 flex items-start gap-4">
							{#if $detailsStore.deployment.authorAvatarUrl}
								<div class="relative h-10 w-10 shrink-0">
									<div
										class="absolute inset-0 flex items-center justify-center rounded-full border border-border bg-muted"
									>
										<User class="h-5 w-5 text-muted-foreground" />
									</div>
									<img
										src={$detailsStore.deployment.authorAvatarUrl}
										alt=""
										class="relative h-10 w-10 rounded-full border border-border"
									/>
								</div>
							{:else}
								<div
									class="flex h-10 w-10 items-center justify-center rounded-full border border-border bg-muted"
								>
									<User class="h-5 w-5 text-muted-foreground" />
								</div>
							{/if}
							<div class="min-w-0 flex-1">
								<p class="truncate text-sm font-medium text-foreground">
									{$detailsStore.deployment.commitMessage || 'No commit message available'}
								</p>
								<div class="mt-1 flex items-center gap-2 text-xs text-muted-foreground">
									<span class="font-semibold text-foreground">
										{$detailsStore.deployment.authorName || 'Unknown Author'}
									</span>
									<span>•</span>
									<code class="text-[11px]">
										{$detailsStore.deployment.commitSha?.substring(0, 7)}
									</code>
									<button
										class="ml-1 text-muted-foreground hover:text-foreground"
										onclick={() =>
											copyToClipboard($detailsStore.deployment.commitSha || '', 'commit')}
									>
										{#if copiedKey === 'commit'}
											<Check class="h-3 w-3 text-primary" />
										{:else}
											<Copy class="h-3 w-3" />
										{/if}
									</button>
									<span>•</span>
									<span>{getRelativeTime($detailsStore.deployment.createdAt)}</span>
								</div>
							</div>
						</div>
					</div>

					<div class="grid gap-6 border-t border-border/50 pt-6 sm:grid-cols-2">
						<div>
							<Label class="text-xs text-muted-foreground">Created</Label>
							<p class="mt-2 text-sm font-medium">
								{getRelativeTime($detailsStore.app.createdAt)}
							</p>
						</div>
						<div>
							<Label class="text-xs text-muted-foreground">Last Updated</Label>
							<p class="mt-2 text-sm font-medium">
								{getRelativeTime($detailsStore.app.updatedAt)}
							</p>
						</div>
					</div>
				</CardContent>
			</Card>

			<Card class="bg-card/70">
				<CardHeader class="space-y-2">
					<div class="flex items-center justify-between">
						<CardTitle>Current Status</CardTitle>
						<span
							class={`rounded-full border px-2.5 py-1 text-xs font-semibold ${getStatusStyles(
								$detailsStore.deployment.status
							)}`}
						>
							{getStatusLabel($detailsStore.deployment.status)}
						</span>
					</div>
					<CardDescription>Real-time deployment tracking.</CardDescription>
				</CardHeader>
				<CardContent class="space-y-4">
					<div class="space-y-2">
						<Label class="text-xs text-muted-foreground">Triggered By</Label>
						<div class="flex items-center gap-2">
							<p class="text-sm font-medium">
								{getTriggerLabel($detailsStore.deployment.triggeredBy)}
							</p>
						</div>
					</div>
					<div class="flex flex-wrap gap-2">
						<Button
							variant="outline"
							size="sm"
							class="flex-1"
							href={resolve(`/apps/${page.params.id}/deployments` as any)}
						>
							<History class="mr-2 h-4 w-4" />
							History
						</Button>
						<Button
							variant="outline"
							size="sm"
							class="flex-1"
							href={resolve(
								`/apps/${page.params.id}/deployments/${$detailsStore.deployment.id}/logs` as any
							)}
						>
							<Terminal class="mr-2 h-4 w-4" />
							Build Logs
						</Button>
						<Button
							variant="outline"
							size="sm"
							class="flex-1"
							href={resolve(`/apps/${page.params.id}/logs` as any)}
						>
							<Terminal class="mr-2 h-4 w-4" />
							Logs
						</Button>
					</div>
					<Button onclick={onRedeploy} disabled={redeploying} class="w-full">
						<RotateCcw class="mr-2 h-4 w-4" />
						{redeploying ? 'Redeploying...' : 'Redeploy'}
					</Button>
				</CardContent>
			</Card>
		</div>
	{/if}
</div>
