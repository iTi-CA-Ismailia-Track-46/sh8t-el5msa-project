<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { getAccessToken } from '$lib/auth/token';

	onMount(async () => {
		await goto(resolve(getAccessToken() ? '/apps' : '/login'));
	});
</script>

<p>Redirecting...</p>
