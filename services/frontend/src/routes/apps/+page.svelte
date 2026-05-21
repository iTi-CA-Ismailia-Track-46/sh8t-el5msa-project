<script lang="ts">
	import { onMount } from 'svelte';
	import { resolve } from '$app/paths';
	import { getApps } from '$lib/api/apps';
	import { redirectIfAnonymous } from '$lib/auth/guards';
	import { getAccessToken } from '$lib/auth/token';
	import { Button } from '$lib/components/ui/button';
	import { Skeleton } from '$lib/components/ui/skeleton';
	import { toast } from 'svelte-sonner';
	import { Plus } from 'lucide-svelte';
	import type { components } from '$lib/types/generated';
	import { getRelativeTime } from '$lib/utils/time';

	let apps = $state<components['schemas']['AppDto'][]>([]);
	let loading = $state(true);
	let loadFailed = $state(false);

	onMount(async () => {
		const allowed = await redirectIfAnonymous();
		if (!allowed) return;

		const token = getAccessToken();
		if (!token) return;

		try {
			apps = await getApps(token);
		} catch (err) {
			const message = err instanceof Error ? err.message : 'Failed to load apps';
			toast.error(message);
			loadFailed = true;
		} finally {
			loading = false;
		}
	});

	const getStatusDot = (status: string) => {
		const lower = status?.toLowerCase() || '';
		if (lower.includes('running') || lower.includes('success')) return 'bg-emerald-500';
		if (lower.includes('failed') || lower.includes('error')) return 'bg-rose-500';
		if (lower.includes('building') || lower.includes('pending')) return 'bg-blue-500';
		return 'bg-slate-400';
	};
</script>

<div class="mx-auto max-w-6xl space-y-6">
	<div class="flex flex-wrap items-center justify-between gap-4">
		<div>
			<h1 class="text-3xl font-semibold text-foreground">Projects</h1>
			<p class="mt-1 text-sm text-muted-foreground">Monitor deployments and runtime status.</p>
		</div>
		<a href={resolve('/apps/new')}>
			<Button class="flex items-center gap-2">
				<Plus class="h-4 w-4" />
				New Project
			</Button>
		</a>
	</div>

	<div
		class="overflow-hidden rounded-xl border border-border/60 bg-card/70 shadow-xs backdrop-blur"
	>
		<div
			class="grid grid-cols-[2fr_1fr_1fr_1fr] gap-4 border-b border-border/60 bg-muted/40 px-4 py-3 text-xs font-semibold tracking-wide text-muted-foreground uppercase"
		>
			<span>Name</span>
			<span class="text-center">Branch</span>
			<span class="text-center">Status</span>
			<span class="text-center">Last Updated</span>
		</div>

		{#if loading}
			<div class="divide-y divide-border/60">
				{#each Array.from({ length: 5 }) as _, i (i)}
					<div class="grid grid-cols-[2fr_1fr_1fr_1fr] gap-4 px-4 py-4">
						<Skeleton class="h-4 w-40" />
						<div class="flex justify-center"><Skeleton class="h-4 w-24" /></div>
						<div class="flex justify-center"><Skeleton class="h-4 w-20" /></div>
						<div class="flex justify-center"><Skeleton class="h-4 w-28" /></div>
					</div>
				{/each}
			</div>
		{:else if loadFailed}
			<div class="px-4 py-8 text-sm text-muted-foreground">Unable to load projects right now.</div>
		{:else if apps.length === 0}
			<div class="px-4 py-8 text-sm text-muted-foreground">
				No projects yet. Create your first deployment to get started.
			</div>
		{:else}
			<div class="divide-y divide-border/60">
				{#each apps as app (app.id)}
					<a
						href={resolve('/apps/[id]', { id: String(app.id) })}
						class="grid grid-cols-[2fr_1fr_1fr_1fr] items-center gap-4 px-4 py-4 transition hover:bg-muted/40"
					>
						<div class="flex items-center gap-3">
							<div class={`h-2.5 w-2.5 rounded-full ${getStatusDot(app.status)}`}></div>
							<div>
								<p class="font-medium text-foreground">{app.appName}</p>
								<p class="text-xs text-muted-foreground">App ID: {app.id}</p>
							</div>
						</div>
						<p class="text-center text-sm text-muted-foreground">{app.branch}</p>
						<div class="flex items-center justify-center gap-2 text-sm text-muted-foreground">
							<span class={`h-2 w-2 rounded-full ${getStatusDot(app.status)}`}></span>
							<span class="capitalize">{app.status.toLowerCase()}</span>
						</div>
						<p class="text-center text-sm text-muted-foreground">
							{getRelativeTime(app.updatedAt)}
						</p>
					</a>
				{/each}
			</div>
		{/if}
	</div>
</div>
