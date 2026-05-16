<script lang="ts">
	import './layout.css';
	import favicon from '$lib/assets/favicon.svg';
	import '../app.css';
	import { clearAccessToken, getAccessToken } from '$lib/auth/token';
	import { afterNavigate, goto } from '$app/navigation';
	import { page } from '$app/stores';
	import { resolve } from '$app/paths';
	import { onMount } from 'svelte';

	let { children } = $props();
	let isLoggedIn = $state(false);

	onMount(() => {
		isLoggedIn = Boolean(getAccessToken());

		afterNavigate(() => {
			isLoggedIn = Boolean(getAccessToken());
		});
	});

	const logout = async () => {
		clearAccessToken();
		isLoggedIn = false;
		await goto(resolve('/login'));
	};
</script>

<svelte:head>
	<link rel="icon" href={favicon} />
	<title>Sh8t El5msa Platform</title>
</svelte:head>

<header class="bg-primary text-primary-foreground shadow-md">
	<nav class="container mx-auto flex items-center justify-between p-4">
		<a href={resolve(isLoggedIn ? '/apps' : '/login')} class="flex items-center gap-2">
			<img src="/iti-logo.svg" alt="ITI Logo" class="h-12" />
			<span class="font-bold text-sm">iTi Deployment Platform - Ismailia</span>
		</a>
		<div class="flex items-center gap-6">
			{#if isLoggedIn}
				<a href={resolve('/apps')} class="hover:underline">Apps</a>
				<a href={resolve('/apps/new')} class="hover:underline">Register App</a>
				<button type="button" onclick={logout} class="hover:underline">Logout</button>
			{:else}
				<a href={resolve('/login')} class="hover:underline">Login</a>
			{/if}
		</div>
	</nav>
</header>

<main class="container mx-auto p-4 md:p-8">
	{@render children()}
</main>
