<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { login } from '$lib/api/auth';
	import { ApiError } from '$lib/api/error';
	import { redirectIfAuthenticated } from '$lib/auth/guards';
	import { setTokenPair } from '$lib/auth/token';

	let userName = $state('');
	let password = $state('');
	let loading = $state(false);
	let error = $state('');

	onMount(async () => {
		await redirectIfAuthenticated();
	});

	const submit = async (event: SubmitEvent) => {
		event.preventDefault();
		error = '';
		loading = true;

		try {
			const response = await login({ userName, password });
			setTokenPair(response.data.accessToken, response.data.refreshToken);
			await goto(resolve('/apps'));
		} catch (err) {
			if (err instanceof ApiError) {
				error = err.message;
			} else {
				error = 'Unexpected error while logging in';
			}
		} finally {
			loading = false;
		}
	};
</script>

<section class="card">
	<h1>Login</h1>
	<form onsubmit={submit}>
		<div>
			<label for="username">Username</label>
			<input id="username" bind:value={userName} required />
		</div>
		<div>
			<label for="password">Password</label>
			<input id="password" type="password" bind:value={password} required />
		</div>
		{#if error}
			<p class="error">{error}</p>
		{/if}
		<button type="submit" disabled={loading}>
			{loading ? 'Logging in...' : 'Login'}
		</button>
	</form>
</section>
