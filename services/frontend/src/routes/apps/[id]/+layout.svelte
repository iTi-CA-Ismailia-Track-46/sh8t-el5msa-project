<script lang="ts">
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { page } from '$app/state';
	import { toast } from 'svelte-sonner';
	import { writable } from 'svelte/store';
	import { getAppDetails } from '$lib/api/apps';
	import { redirectIfAnonymous } from '$lib/auth/guards';
	import { getAccessToken } from '$lib/auth/token';
	import { setAppContext } from '$lib/contexts/app-context';
	import { Skeleton } from '$lib/components/ui/skeleton';
	import * as Tabs from '$lib/components/ui/tabs';
	import type { components } from '$lib/types/generated';
	import { getStatusLabel } from '$lib/utils/enum-mapper';

	let { children } = $props();
	let loading = $state(true);

	const detailsStore = writable<components['schemas']['AppDetailsDto'] | null>(null);

	const loadDetails = async (): Promise<components['schemas']['AppDetailsDto'] | null> => {
		const allowed = await redirectIfAnonymous();
		if (!allowed) return null;

		const token = getAccessToken();
		const appId = page.params.id;

		if (!token) {
			await goto(resolve('/login'));
			return null;
		}

		if (!appId) return null;

		// Only show full-page skeleton on first load or when changing apps
		if (!$detailsStore || String($detailsStore.app.id) !== appId) {
			loading = true;
		}

		try {
			const details = await getAppDetails(token, appId);
			detailsStore.set(details);
			return details;
		} catch (err) {
			const message = err instanceof Error ? err.message : 'Failed to load app details';
			toast.error(message);
			return null;
		} finally {
			loading = false;
		}
	};

	setAppContext({ details: detailsStore, refresh: loadDetails });

	const activeTab = $derived.by(() => {
		const path = page.url.pathname;
		if (path.includes('/deployments')) return 'deployments';
		if (path.endsWith('/logs')) return 'logs';
		if (path.endsWith('/settings')) return 'settings';
		return 'overview';
	});

	const tabs = $derived.by(() => {
		const appId = page.params.id;
		return [
			{ label: 'Overview', value: 'overview', href: `/apps/${appId}` },
			{ label: 'Deployments', value: 'deployments', href: `/apps/${appId}/deployments` },
			{ label: 'Logs', value: 'logs', href: `/apps/${appId}/logs` },
			{ label: 'Settings', value: 'settings', href: `/apps/${appId}/settings` }
		];
	});

	const getStatusStyles = (status: string) => {
		const lower = status?.toLowerCase() || '';
		if (lower.includes('running') || lower.includes('success')) {
			return 'bg-emerald-500/10 text-emerald-600 border-emerald-500/20';
		}
		if (lower.includes('failed') || lower.includes('error')) {
			return 'bg-rose-500/10 text-rose-600 border-rose-500/20';
		}
		if (lower.includes('building') || lower.includes('pending')) {
			return 'bg-blue-500/10 text-blue-600 border-blue-500/20';
		}
		return 'bg-muted text-muted-foreground border-border';
	};

	const handleTabChange = async (value: string) => {
		const target = tabs.find((tab: any) => tab.value === value);
		if (!target) return;
		await goto(resolve(target.href as any));
	};

	let currentAppId = '';
	$effect(() => {
		const newAppId = page.params.id;
		if (newAppId && newAppId !== currentAppId) {
			currentAppId = newAppId;
			loadDetails();
		}
	});
</script>

<section class="space-y-6">
	<div class="rounded-xl border border-border/60 bg-card/70 p-5 shadow-xs backdrop-blur">
		{#if loading}
			<div class="space-y-2">
				<Skeleton class="h-7 w-52" />
				<Skeleton class="h-4 w-40" />
			</div>
		{:else if $detailsStore}
			<div class="flex flex-wrap items-center justify-between gap-4">
				<div>
					<h1 class="text-2xl font-semibold text-foreground">{$detailsStore.app.appName}</h1>
					<p class="text-xs text-muted-foreground">App ID: {$detailsStore.app.id}</p>
				</div>
				<span
					class={`rounded-full border px-3 py-1 text-xs font-semibold ${getStatusStyles(
						$detailsStore.app.status
					)}`}
				>
					{getStatusLabel($detailsStore.app.status)}
				</span>
			</div>
		{/if}
		<div class="mt-4">
			<Tabs.Root value={activeTab} onValueChange={handleTabChange}>
				<Tabs.List variant="line" class="w-full justify-start gap-4 border-b border-border/50">
					{#each tabs as tab (tab.value)}
						<Tabs.Trigger value={tab.value}>{tab.label}</Tabs.Trigger>
					{/each}
				</Tabs.List>
			</Tabs.Root>
		</div>
	</div>

	{@render children()}
</section>
