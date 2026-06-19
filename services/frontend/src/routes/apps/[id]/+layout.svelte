<script lang="ts">
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { page } from '$app/state';
	import * as Tabs from '$lib/components/ui/tabs';
	import { getStatusLabel, getStatusStyles } from '$lib/utils/enum-mapper';
	import { Button } from '$lib/components/ui/button';
	import { Bug } from 'lucide-svelte';

	let { children, data } = $props();
	const details = $derived(data.details);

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
		] as const;
	});

	const handleTabChange = async (value: string) => {
		const target = tabs.find((tab) => tab.value === value);
		if (!target) return;
		await goto(resolve(target.href));
	};
</script>

<section class="space-y-6">
	<div class="rounded-xl border border-border/60 bg-card/70 p-5 shadow-xs backdrop-blur">
		<div class="flex flex-wrap items-center justify-between gap-4">
			<div>
				<h1 class="text-2xl font-semibold text-foreground">{details.app.appName}</h1>
				<p class="text-xs text-muted-foreground">App ID: {details.app.id}</p>
			</div>
			<span
				class={`rounded-full border px-3 py-1 text-xs font-semibold ${getStatusStyles(
					details.app.status
				)}`}
			>
				{getStatusLabel(details.app.status)}
			</span>
		</div>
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

<div class="fixed right-6 bottom-6 z-50">
	<Button
		href={resolve(`/contact?appId=${details?.app?.id || page.params.id}`)}
		variant="outline"
		size="sm"
		class="flex h-9 w-9 items-center justify-center rounded-full border-border bg-background/80 px-0 shadow-lg backdrop-blur-md transition-all duration-200 hover:scale-105 hover:bg-accent/80 active:scale-95 md:w-auto md:gap-2 md:px-4"
	>
		<Bug class="h-4 w-4 text-muted-foreground" />
		<span class="hidden md:inline">Report a bug</span>
	</Button>
</div>
