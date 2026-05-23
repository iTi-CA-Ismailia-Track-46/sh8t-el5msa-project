<script lang="ts">
	import { onMount } from 'svelte';
	import { page } from '$app/stores';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { getAccessToken } from '$lib/auth/token';
	import { addInstallationToUser } from '$lib/api/github';

	onMount(async () => {
		const installationId = $page.url.searchParams.get('installation_id');
		const token = getAccessToken();

		if (!installationId) {
			console.error('No installation_id found in URL');
			await goto(resolve('/apps'));
			return;
		}

		if (!token) {
			console.error('No access token found, redirecting to login');
			await goto(resolve('/login'));
			return;
		}

		try {
			await addInstallationToUser(token, installationId);
		} catch (error) {
			console.error('Failed to register GitHub installation:', error);
		} finally {
			await goto(resolve('/apps/new'));
		}
	});
</script>

<div class="flex h-screen items-center justify-center">
	<div class="text-center">
		<h1 class="text-2xl font-bold">Completing GitHub Installation...</h1>
		<p class="text-muted-foreground">Please wait while we set things up.</p>
	</div>
</div>
