<script lang="ts">
	import './layout.css';
	import favicon from '$lib/assets/favicon.svg';
	import '../app.css';
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { mode, ModeWatcher } from 'mode-watcher';
	import { Toaster } from 'svelte-sonner';
	import AppSidebar from '$lib/components/app-sidebar.svelte';
	import Breadcrumbs from '$lib/components/breadcrumbs.svelte';
	import * as Sidebar from '$lib/components/ui/sidebar';
	import { resolve } from '$app/paths';

	let { children, data } = $props();
	const user = $derived(data?.user ?? null);
	const isLoggedIn = $derived(Boolean(user));
	let sidebarOpen = $state(true);
	const isAuthRoute = $derived(page.url.pathname.startsWith('/login'));
	const isDocsRoute = $derived(page.url.pathname.startsWith('/docs'));

	const logout = async () => {
		await fetch('/api/auth/logout', { method: 'POST' });
		await goto(resolve('/login'));
	};
</script>

<svelte:head>
	<link rel="icon" href={favicon} />
	<title>Sh8t El5msa Platform</title>
</svelte:head>

<ModeWatcher themeColors={{ light: '#ffffff', dark: '#0a0a0a' }} />

<Toaster
	position="top-right"
	theme={mode.current}
	toastOptions={{
		style:
			mode.current === 'dark'
				? 'background: hsl(0 0% 9%); color: hsl(0 0% 98%); border: 1px solid hsl(0 0% 18%);'
				: 'background: hsl(0 0% 100%); color: hsl(0 0% 6.7%); border: 1px solid hsl(0 0% 89.8%);'
	}}
/>

<Sidebar.Provider bind:open={sidebarOpen} class="bg-background">
	{#if isAuthRoute}
		<Sidebar.Inset class="flex min-h-svh items-center justify-center px-6 py-10">
			{@render children()}
		</Sidebar.Inset>
	{:else if isDocsRoute}
		<div class="flex min-h-svh w-full flex-col">
			{@render children()}
		</div>
	{:else}
		<AppSidebar onLogout={isLoggedIn ? logout : undefined} />
		<Sidebar.Inset>
			<header
				class="sticky top-0 z-20 flex items-center justify-between border-b border-border/60 bg-background/80 px-6 py-4 backdrop-blur"
			>
				<div class="flex items-center gap-3">
					<Sidebar.Trigger />
					<Breadcrumbs />
				</div>
			</header>
			<main class="flex flex-1 flex-col px-6 py-6">
				{@render children()}
			</main>
		</Sidebar.Inset>
	{/if}
</Sidebar.Provider>
