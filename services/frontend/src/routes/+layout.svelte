<script lang="ts">
	import favicon from '$lib/assets/favicon.svg';
	import '../app.css';
	import { clearAccessToken, getAccessToken } from '$lib/auth/token';
	import { afterNavigate, goto } from '$app/navigation';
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

<header class="app-header">
	<nav class="container nav">
		<a href={resolve(isLoggedIn ? '/apps' : '/login')} class="brand">Sh8t El5msa Platform</a>
		<div class="links">
			{#if isLoggedIn}
				<a href={resolve('/apps')}>Apps</a>
				<a href={resolve('/apps/new')}>Register App</a>
				<button type="button" onclick={logout}>Logout</button>
			{:else}
				<a href={resolve('/login')}>Login</a>
			{/if}
		</div>
	</nav>
</header>

<main class="container">
	{@render children()}
</main>
