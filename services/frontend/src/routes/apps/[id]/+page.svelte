<script lang="ts">
	import { page } from '$app/state';
	import { redeployApp, getAppStatus, getAppSshUrl } from '$lib/api/apps';
	import { ApiError } from '$lib/api/error';
	import { Button } from '$lib/components/ui/button';
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Label } from '$lib/components/ui/label';
	import { toast } from 'svelte-sonner';
	import { showApiErrorToast } from '$lib/utils/toast';
	import {
		Check,
		Copy,
		ExternalLink,
		GitBranch,
		History,
		RotateCcw,
		Terminal,
		User,
		FileText,
		BookOpen,
		Bug
	} from 'lucide-svelte';
	import {
		getStatusLabel,
		getTriggerLabel,
		getTriggerStyles,
		getAppTypeLabel,
		getStatusStyles
	} from '$lib/utils/enum-mapper';
	import { getRelativeTime } from '$lib/utils/time';
	import { createApiClient } from '$lib/api/client';
	import type { components } from '$lib/types/generated.js';
	import { invalidateAll, goto } from '$app/navigation';
	import { onMount, onDestroy } from 'svelte';
	import { resolve } from '$app/paths';

	let { data } = $props();
	const appId = page.params.id;

	let polledAppOverrides = $state<Partial<typeof data.details.app>>({});
	let polledDeploymentOverrides = $state<Partial<typeof data.details.deployment>>({});

	let details = $derived({
		...data.details,
		app: {
			...data.details!.app,
			...polledAppOverrides
		},
		deployment: {
			...data.details!.deployment,
			...polledDeploymentOverrides
		}
	});

	const api = createApiClient(fetch);

	let redeploying = $state(false);
	let isGettingSshUrl = $state(false);
	let copiedKey = $state<string | null>(null);
	let pollingIntervalId: ReturnType<typeof setInterval>;

	const getRepoUrl = (app: components['schemas']['AppDto']): string | undefined => {
		if (app.appConfig && 'gitUrl' in app.appConfig) {
			return app.appConfig.gitUrl as string;
		}
		return undefined;
	};

	const getBranch = (app: components['schemas']['AppDto']): string | undefined => {
		if (app.appConfig && 'gitBranch' in app.appConfig) {
			return app.appConfig.gitBranch as string;
		}
		return undefined;
	};

	const getImageRef = (app: components['schemas']['AppDto']): string | undefined => {
		if (app.appConfig && 'imageRef' in app.appConfig) {
			return app.appConfig.imageRef as string;
		}
		return undefined;
	};

	let repoUrl = $derived(getRepoUrl(details.app));
	let branch = $derived(getBranch(details.app));
	let imageRef = $derived(getImageRef(details.app));

	const activeStates = new Set(['BUILDING', 'DEPLOYING']);
	let lastStatus: components['schemas']['DeploymentDto']['status'] | undefined = undefined;

	const pollAppStatus = async () => {
		if (!appId || !data.details) return;

		try {
			const status = await getAppStatus(api, appId);

			if (status.app) {
				polledAppOverrides = {
					status: status.app.status,
					url: status.app.url
				};
			}

			if (status.deployment) {
				polledDeploymentOverrides = {
					id: status.deployment.id,
					status: status.deployment.status,
					createdAt: status.deployment.createdAt
				};
			}

			const currentStatus = status.deployment?.status;

			// If status was active and now is not, refresh the big query once to get full commit info etc.
			if (lastStatus && activeStates.has(lastStatus) && !activeStates.has(currentStatus!)) {
				polledAppOverrides = {};
				polledDeploymentOverrides = {};

				await invalidateAll();
			}

			lastStatus = currentStatus;
		} catch {
			// Silently fail on polling errors
		}
	};

	onMount(() => {
		pollingIntervalId = setInterval(pollAppStatus, 10000);
		return () => clearInterval(pollingIntervalId);
	});

	onDestroy(() => {
		if (pollingIntervalId) {
			clearInterval(pollingIntervalId);
		}
	});

	const onRedeploy = async () => {
		if (!appId) {
			toast.error('Missing app id');
			return;
		}

		redeploying = true;
		try {
			const deployment = await redeployApp(api, appId);
			toast.success(`Redeploy triggered (${getStatusLabel(deployment.status)})`);
			await invalidateAll();
		} catch (err) {
			if (err instanceof ApiError && err.status === 401) {
				await goto(resolve('/login'));
				return;
			}
			showApiErrorToast(err, 'Redeploy failed');
		} finally {
			redeploying = false;
		}
	};

	const onSsh = async () => {
		if (!appId) {
			toast.error('Missing app id');
			return;
		}

		isGettingSshUrl = true;
		try {
			const { connectionUrl } = await getAppSshUrl(api, appId);
			const terminalUrl = resolve(
				`/terminal?connectionUrl=${encodeURIComponent(connectionUrl)}&appId=${appId}`
			);
			window.open(terminalUrl, '_blank', 'noopener,noreferrer');
		} catch (err) {
			const message = err instanceof ApiError ? err.message : 'Failed to get SSH URL';
			showApiErrorToast(err, message);
		} finally {
			isGettingSshUrl = false;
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
			showApiErrorToast(err, 'Failed to copy');
		}
	};

	const openExternal = (url: string) => {
		if (!url) return;
		if (typeof window !== 'undefined') {
			window.open(url, '_blank', 'noopener,noreferrer');
		}
	};
</script>

<div class="space-y-6">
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
							{getAppTypeLabel(details.app.appType)}
						</p>
					</div>
					{#if details.app.appType !== 'DOCKER_IMAGE'}
						<div>
							<Label class="text-xs text-muted-foreground">Repository</Label>
							<div class="mt-2 flex items-center gap-2">
								<Button
									variant="link"
									class="h-auto gap-2 p-0 text-sm font-medium"
									onclick={() => openExternal(repoUrl!)}
								>
									<ExternalLink class="h-4 w-4" />
									{repoUrl?.replace('https://github.com/', '')}
								</Button>
								<Button
									variant="ghost"
									size="icon-xs"
									onclick={() => copyToClipboard(repoUrl!, 'repo')}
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
								{branch}
							</div>
						</div>
					{:else}
						<div>
							<Label class="text-xs text-muted-foreground">Image Reference</Label>
							<p class="mt-2 text-sm font-medium">{imageRef}</p>
						</div>
					{/if}
					<div>
						<Label class="text-xs text-muted-foreground">Production URL</Label>
						{#if details.app.url}
							<div class="mt-2 flex items-center gap-2">
								<Button
									variant="link"
									class="h-auto p-0 text-sm font-medium text-primary"
									onclick={() => openExternal(details.app.url || '')}
								>
									{details.app.url}
								</Button>
								<Button
									variant="ghost"
									size="icon-xs"
									onclick={() => copyToClipboard(details.app.url || '', 'prod')}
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
						{#if details.deployment.authorAvatarUrl}
							<div class="relative h-10 w-10 shrink-0">
								<div
									class="absolute inset-0 flex items-center justify-center rounded-full border border-border bg-muted"
								>
									<User class="h-5 w-5 text-muted-foreground" />
								</div>
								<img
									src={details.deployment.authorAvatarUrl}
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
								{details.deployment.commitMessage || 'No commit message available'}
							</p>
							<div class="mt-1 flex items-center gap-2 text-xs text-muted-foreground">
								<span class="font-semibold text-foreground">
									{details.deployment.authorName || 'Unknown Author'}
								</span>
								<span>•</span>
								<code class="text-[11px]">
									{details.deployment.commitSha?.substring(0, 7)}
								</code>
								<button
									class="ml-1 text-muted-foreground hover:text-foreground"
									onclick={() => copyToClipboard(details.deployment.commitSha || '', 'commit')}
								>
									{#if copiedKey === 'commit'}
										<Check class="h-3 w-3 text-primary" />
									{:else}
										<Copy class="h-3 w-3" />
									{/if}
								</button>
								<span>•</span>
								<span>{getRelativeTime(details.deployment.createdAt)}</span>
							</div>
						</div>
					</div>
				</div>

				<div class="grid gap-6 border-t border-border/50 pt-6 sm:grid-cols-2">
					<div>
						<Label class="text-xs text-muted-foreground">Created</Label>
						<p class="mt-2 text-sm font-medium">
							{getRelativeTime(details.app.createdAt)}
						</p>
					</div>
					<div>
						<Label class="text-xs text-muted-foreground">Last Updated</Label>
						<p class="mt-2 text-sm font-medium">
							{getRelativeTime(details.app.updatedAt)}
						</p>
					</div>
				</div>
			</CardContent>
		</Card>

		<Card class="flex h-full flex-col border-border/50 bg-card/70 shadow-sm">
			<CardHeader class="pb-4">
				<div class="flex items-center justify-between">
					<CardTitle class="text-lg font-semibold tracking-tight">Current Status</CardTitle>
					<span
						class={`rounded-full border px-2.5 py-0.5 text-xs font-medium shadow-sm transition-colors ${getStatusStyles(
							details.deployment.status
						)}`}
					>
						{getStatusLabel(details.deployment.status)}
					</span>
				</div>
				<CardDescription>Real-time deployment tracking.</CardDescription>
			</CardHeader>

			<CardContent class="flex grow flex-col gap-6">
				<div
					class="mb-9 flex items-center justify-between rounded-lg border border-border/50 bg-muted/30 p-3"
				>
					<div class="space-y-1">
						<Label class="mb-3 text-xs font-medium tracking-wider text-muted-foreground uppercase">
							Triggered By
						</Label>
						<div class="flex items-center">
							<span
								class={`rounded-full border bg-background px-2 py-0.5 text-xs font-medium shadow-sm ${getTriggerStyles(
									details.deployment.triggeredBy
								)}`}
							>
								{getTriggerLabel(details.deployment.triggeredBy)}
							</span>
						</div>
					</div>
				</div>

				<div class="border-t border-border/50 pt-6">
					<div class="grid grid-cols-1 gap-3 md:grid-cols-2">
						<Button
							variant="outline"
							size="sm"
							class="w-full shadow-sm"
							href={resolve(`/apps/${page.params.id}/deployments`)}
						>
							<History class="mr-2 h-4 w-4 text-muted-foreground" />
							History
						</Button>
						<Button
							variant="outline"
							size="sm"
							class="w-full shadow-sm"
							href={resolve(`/apps/${page.params.id}/deployments/${details.deployment.id}/logs`)}
						>
							<FileText class="mr-2 h-4 w-4 text-muted-foreground" />
							Build Logs
						</Button>
						<Button
							variant="outline"
							size="sm"
							class={`w-full shadow-sm ${details.app.appType === 'STATIC' ? 'md:col-span-2' : ''}`}
							href={resolve(`/apps/${page.params.id}/logs`)}
						>
							<BookOpen class="mr-2 h-4 w-4 text-muted-foreground" />
							Logs
						</Button>
						<Button
							variant="outline"
							size="sm"
							class={'w-full shadow-sm'}
							href={resolve(`/contact?appId=${appId}`)}
						>
							<Bug class="mr-2 h-4 w-4 text-muted-foreground" />
							Report a bug
						</Button>
						{#if details.app.appType !== 'STATIC'}
							<Button
								variant="outline"
								size="sm"
								class="w-full shadow-sm"
								onclick={onSsh}
								disabled={isGettingSshUrl}
							>
								<Terminal class="mr-2 h-4 w-4 text-muted-foreground" />
								{isGettingSshUrl ? 'Connecting...' : 'SSH'}
							</Button>
						{/if}
					</div>
				</div>

				<div class="mt-auto border-t border-border/50 pt-8">
					<Button onclick={onRedeploy} disabled={redeploying} class="w-full shadow-sm">
						<RotateCcw class={`mr-2 h-4 w-4 ${redeploying ? 'animate-spin' : ''}`} />
						{redeploying ? 'Redeploying...' : 'Redeploy'}
					</Button>
				</div>
			</CardContent>
		</Card>
	</div>
</div>
