<script lang="ts">
	import { onMount } from 'svelte';
	import { page } from '$app/state';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { getAppDeployments, getAppDetails } from '$lib/api/apps';
	import { ApiError } from '$lib/api/error';
	import { getAccessToken } from '$lib/auth/token';
	import { Button } from '$lib/components/ui/button';
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Skeleton } from '$lib/components/ui/skeleton';
	import { toast } from 'svelte-sonner';
	import { Check, Copy, Terminal, User } from 'lucide-svelte';
	import type { components } from '$lib/types/generated';
	import { getStatusLabel, getTriggerLabel } from '$lib/utils/enum-mapper';
	import { getRelativeTime } from '$lib/utils/time';

	const appId = $derived(page.params.id as string);
	let appDetails = $state<components['schemas']['AppDetailsDto'] | null>(null);
	let deploymentsPage = $state<components['schemas']['PaginatedResponseDeploymentDto'] | null>(
		null
	);
	let loading = $state(true);
	let currentPage = $state(0);
	let copiedKey = $state<string | null>(null);

	const loadData = async (pageToLoad: number) => {
		const token = getAccessToken();
		if (!token) {
			await goto(resolve('/login'));
			return;
		}

		if (!appId) {
			toast.error('App ID is required');
			loading = false;
			return;
		}

		loading = true;
		try {
			const [details, deps] = await Promise.all([
				getAppDetails(token, appId),
				getAppDeployments(token, appId, pageToLoad)
			]);
			appDetails = details;
			console.log(deps);
			deploymentsPage = deps;
			currentPage = pageToLoad;
		} catch (err) {
			const message = err instanceof ApiError ? err.message : 'Failed to load deployments';
			toast.error(message);
		} finally {
			loading = false;
		}
	};

	onMount(() => {
		loadData(0);
	});

	const getStatusColor = (status: string) => {
		const lower = status?.toLowerCase() || '';
		if (lower.includes('success'))
			return 'text-emerald-600 bg-emerald-500/10 border-emerald-500/20';
		if (lower.includes('failed') || lower.includes('error'))
			return 'text-rose-600 bg-rose-500/10 border-rose-500/20';
		return 'text-blue-600 bg-blue-500/10 border-blue-500/20';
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
</script>

<div class="mx-auto max-w-6xl space-y-4">
	<div>
		<h2 class="text-xl font-semibold text-foreground">Deployment History</h2>
		<p class="text-xs text-muted-foreground">All deployments for this application.</p>
	</div>

	<Card class="bg-card/70">
		<CardHeader>
			<CardTitle>{appDetails?.app.appName || 'Deployments'}</CardTitle>
			<CardDescription>Review build status, commit details, and logs.</CardDescription>
		</CardHeader>
		<CardContent>
			{#if loading && !deploymentsPage}
				<div class="space-y-3">
					{#each Array.from({ length: 4 }) as _, i (i)}
						<Skeleton class="h-10 w-full" />
					{/each}
				</div>
			{:else if deploymentsPage}
				<div class="overflow-x-auto">
					<table class="w-full text-left text-sm">
						<thead>
							<tr class="border-b text-xs tracking-wide text-muted-foreground uppercase">
								<th class="pb-3 pl-2 font-medium">Status</th>
								<th class="pb-3 font-medium">Commit</th>
								<th class="pb-3 font-medium">Message</th>
								<th class="pb-3 font-medium">Author</th>
								<th class="pb-3 font-medium">Trigger</th>
								<th class="pb-3 font-medium">Created</th>
								<th class="pr-2 pb-3 text-right font-medium">Actions</th>
							</tr>
						</thead>
						<tbody class="divide-y">
							{#each deploymentsPage.content as dep (dep.id)}
								<tr class="transition hover:bg-muted/40">
									<td class="py-4 pl-2">
										<span
											class={`rounded-full border px-2.5 py-0.5 text-xs font-semibold ${getStatusColor(
												dep.status
											)}`}
										>
											{getStatusLabel(dep.status)}
										</span>
									</td>
									<td class="py-4">
										<div class="flex items-center gap-2">
											<code class="rounded bg-muted px-1.5 py-0.5 text-xs">
												{dep.commitSha?.substring(0, 7)}
											</code>
											<button
												onclick={() => copyToClipboard(dep.commitSha, `sha-${dep.id}`)}
												class="text-muted-foreground hover:text-foreground"
											>
												{#if copiedKey === `sha-${dep.id}`}
													<Check class="h-3.5 w-3.5 text-primary" />
												{:else}
													<Copy class="h-3.5 w-3.5" />
												{/if}
											</button>
										</div>
									</td>
									<td class="max-w-50 py-4">
										<p class="truncate text-sm font-medium text-foreground">
											{dep.commitMessage || '—'}
										</p>
									</td>
									<td class="py-4">
										<div class="flex items-center gap-2">
											{#if dep.authorAvatarUrl}
												<img
													src={dep.authorAvatarUrl}
													alt={dep.authorName}
													class="h-5 w-5 rounded-full"
												/>
											{:else}
												<User class="h-4 w-4 text-muted-foreground" />
											{/if}
											<span class="text-sm text-muted-foreground">{dep.authorName || '—'}</span>
										</div>
									</td>
									<td class="py-4 text-sm text-muted-foreground">
										{getTriggerLabel(dep.triggeredBy)}
									</td>
									<td class="py-4 text-sm text-muted-foreground">
										{getRelativeTime(dep.createdAt)}
									</td>
									<td class="py-4 pr-2 text-right">
										<Button
											variant="ghost"
											size="sm"
											onclick={() =>
												goto(resolve(`/apps/${appId}/deployments/${dep.id}/logs` as any))}
										>
											<Terminal class="mr-2 h-4 w-4" />
											Logs
										</Button>
									</td>
								</tr>
							{/each}
						</tbody>
					</table>
				</div>

				<div class="mt-6 flex flex-wrap items-center justify-between gap-3 border-t pt-4">
					<div class="text-xs text-muted-foreground">
						Showing {deploymentsPage.pageNumber * deploymentsPage.pageSize + 1} to {Math.min(
							(deploymentsPage.pageNumber + 1) * deploymentsPage.pageSize,
							deploymentsPage.totalElements
						)} of {deploymentsPage.totalElements} deployments
					</div>
					<div class="flex items-center gap-2">
						<Button
							variant="outline"
							size="sm"
							disabled={deploymentsPage.isFirst}
							onclick={() => loadData(currentPage - 1)}
						>
							Previous
						</Button>
						<div class="flex items-center gap-1">
							{#each Array.from({ length: deploymentsPage.totalPages }, (_, i) => i) as p (p)}
								{#if Math.abs(p - currentPage) < 3 || p === 0 || p === deploymentsPage.totalPages - 1}
									<Button
										variant={p === currentPage ? 'default' : 'ghost'}
										size="sm"
										class="h-8 w-8 p-0"
										onclick={() => loadData(p)}
									>
										{p + 1}
									</Button>
								{:else if Math.abs(p - currentPage) === 3}
									<span class="px-1 text-muted-foreground">...</span>
								{/if}
							{/each}
						</div>
						<Button
							variant="outline"
							size="sm"
							disabled={deploymentsPage.isLast}
							onclick={() => loadData(currentPage + 1)}
						>
							Next
						</Button>
					</div>
				</div>
			{/if}
		</CardContent>
	</Card>
</div>
