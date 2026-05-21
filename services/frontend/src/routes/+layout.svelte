<script lang="ts">
	import './layout.css';
	import favicon from '$lib/assets/favicon.svg';
	import '../app.css';
	import { clearAccessToken, getAccessToken } from '$lib/auth/token';
	import { authUser } from '$lib/auth/user.svelte';
	import { verifyToken } from '$lib/api/auth';
	import { afterNavigate, goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { page } from '$app/state';
	import { onMount } from 'svelte';
	import { ModeWatcher, mode } from 'mode-watcher';
	import { Toaster } from 'svelte-sonner';
	import AppSidebar from '$lib/components/app-sidebar.svelte';
	import Breadcrumbs from '$lib/components/breadcrumbs.svelte';
	import * as Sidebar from '$lib/components/ui/sidebar';

	let { children } = $props();
	let isLoggedIn = $state(false);
	let sidebarOpen = $state(true);
	const isAuthRoute = $derived(page.url.pathname.startsWith('/login'));

	onMount(async () => {
		const token = getAccessToken();
		isLoggedIn = Boolean(token);

		if (isLoggedIn && token) {
			try {
				const response = await verifyToken(token);
				authUser.setUser({ userName: response.data.userName });
			} catch (err) {
				console.error('Session verification failed:', err);
				logout();
			}
		}
	});

	const logout = async () => {
		clearAccessToken();
		authUser.setUser(null);
		isLoggedIn = false;
		await goto(resolve('/login'));
	};
</script>

<svelte:head>
	<link rel="icon" href={favicon} />
	<title>Sh8t El5msa Platform</title>
</svelte:head>

<ModeWatcher themeColors={{ light: '#ffffff', dark: '#0a0a0a' }} />

<Sidebar.Provider bind:open={sidebarOpen} class="bg-background">
	{#if isAuthRoute}
		<Sidebar.Inset class="flex min-h-svh items-center justify-center px-6 py-10">
			{@render children()}
		</Sidebar.Inset>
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
			<main class="flex-1 px-6 py-6">
				{@render children()}
			</main>
		</Sidebar.Inset>
	{/if}
</Sidebar.Provider>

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
