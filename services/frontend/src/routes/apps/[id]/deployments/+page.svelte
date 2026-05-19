<script lang="ts">
	import { onMount } from 'svelte';
	import { page } from '$app/state';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { getAppDeployments, getAppDetails } from '$lib/api/apps';
	import { getAccessToken } from '$lib/auth/token';
	import { Button } from '$lib/components/ui/button';
	import {
		Card,
		CardContent,
		CardHeader,
		CardTitle,
		CardDescription
	} from '$lib/components/ui/card';
	import { ArrowLeft, ChevronLeft, ChevronRight, Check, Copy, Terminal } from 'lucide-svelte';
	import type { components } from '$lib/types/generated';

	let appId = page.params.id as string;
	let appDetails = $state<components['schemas']['AppDetailsDto'] | null>(null);
	let deploymentsPage = $state<components['schemas']['PaginatedResponseDeploymentDto'] | null>(
		null
	);
	let loading = $state(true);
	let error = $state('');
	let currentPage = $state(0);
	let copiedKey = $state<string | null>(null);

	const loadData = async (pageToLoad: number) => {
		const token = getAccessToken();
		if (!token) {
			await goto(resolve('/login'));
			return;
		}

		if (!appId) {
			error = 'App ID is required';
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
			deploymentsPage = deps;
			currentPage = pageToLoad;
		} catch (err: any) {
			error = err.message || 'Failed to load deployments';
		} finally {
			loading = false;
		}
	};

	onMount(() => {
		loadData(0);
	});

	const getStatusColor = (status: string) => {
		const lower = status?.toLowerCase() || '';
		if (lower.includes('success')) return 'text-green-600 bg-green-50 border-green-200';
		if (lower.includes('failed') || lower.includes('error'))
			return 'text-red-600 bg-red-50 border-red-200';
		return 'text-blue-600 bg-blue-50 border-blue-200';
	};

	const copyToClipboard = (text: string, key: string) => {
		navigator.clipboard.writeText(text);
		copiedKey = key;
		setTimeout(() => {
			copiedKey = null;
		}, 2000);
	};
</script>

<div class="mx-auto max-w-6xl space-y-6">
	<div class="flex items-center gap-4">
		<Button variant="ghost" onclick={() => goto(resolve(`/apps/${appId}`))}>
			<ArrowLeft class="mr-2 h-4 w-4" />
			Back to App
		</Button>
		<h1 class="text-3xl font-bold">Deployment History</h1>
	</div>

	{#if loading && !deploymentsPage}
		<div class="flex justify-center py-12">
			<p class="text-slate-500">Loading deployment history...</p>
		</div>
	{:else if error}
		<Card class="border-red-200 bg-red-50 text-red-700">
			<CardContent class="pt-6">{error}</CardContent>
		</Card>
	{:else if deploymentsPage}
		<Card>
			<CardHeader>
				<CardTitle>{appDetails?.app.appName}</CardTitle>
				<CardDescription>All deployments for this application</CardDescription>
			</CardHeader>
			<CardContent>
				<div class="overflow-x-auto">
					<table class="w-full text-left text-sm">
						<thead>
							<tr class="border-b text-slate-500">
								<th class="pb-3 pl-2 font-medium">Status</th>
								<th class="pb-3 font-medium">Commit</th>
								<th class="pb-3 font-medium">Trigger</th>
								<th class="pb-3 font-medium">Image Tag</th>
								<th class="pr-2 pb-3 text-right font-medium">Actions</th>
							</tr>
						</thead>
						<tbody class="divide-y">
							{#each deploymentsPage.content as dep (dep.id)}
								<tr class="hover:bg-slate-50">
									<td class="py-4 pl-2">
										<span
											class="rounded-full border px-2.5 py-0.5 text-xs font-semibold {getStatusColor(
												dep.status
											)}"
										>
											{dep.status}
										</span>
									</td>
									<td class="py-4">
										<div class="flex items-center gap-2">
											<code
												class="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-xs text-slate-700"
											>
												{dep.commitSha?.substring(0, 7)}
											</code>
											<button
												onclick={() => copyToClipboard(dep.commitSha, `sha-${dep.id}`)}
												class="text-slate-400 hover:text-slate-600"
											>
												{#if copiedKey === `sha-${dep.id}`}
													<Check class="h-3.5 w-3.5 text-green-600" />
												{:else}
													<Copy class="h-3.5 w-3.5" />
												{/if}
											</button>
										</div>
									</td>
									<td class="py-4 font-medium text-slate-700">{dep.triggeredBy}</td>
									<td class="py-4">
										<code class="text-xs text-slate-500"
											>{dep.imageTag?.split('/').pop() || 'N/A'}</code
										>
									</td>
									<td class="py-4 text-slate-500">
										{new Date(dep.createdAt).toLocaleString()}
									</td>
									<td class="py-4 pr-2 text-right">
										<Button
											variant="ghost"
											size="sm"
											onclick={() => goto(resolve(`/apps/${appId}/deployments/${dep.id}/logs`))}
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

				<!-- Pagination Controls -->
				<div class="mt-6 flex items-center justify-between border-t pt-4">
					<div class="text-xs text-slate-500">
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
							<ChevronLeft class="mr-1 h-4 w-4" />
							Previous
						</Button>
						<div class="flex items-center gap-1">
							{#each Array.from({ length: deploymentsPage.totalPages }, (_, i) => i) as p}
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
									<span class="px-1 text-slate-400">...</span>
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
							<ChevronRight class="ml-1 h-4 w-4" />
						</Button>
					</div>
				</div>
			</CardContent>
		</Card>
	{/if}
</div>
