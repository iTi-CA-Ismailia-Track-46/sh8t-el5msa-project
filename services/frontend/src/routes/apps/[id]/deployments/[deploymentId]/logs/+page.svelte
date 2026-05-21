<script lang="ts">
	import { page } from '$app/state';
	import { writable } from 'svelte/store';
	import LogViewer from '$lib/components/log-viewer.svelte';
	import { getAppContext } from '$lib/contexts/app-context';

	const appContext = getAppContext();
	const detailsStore = appContext?.details ?? writable(null);
	const appName = $derived($detailsStore?.app.appName || 'app');
	const downloadName = $derived(`${appName}-deployment-${page.params.deploymentId}-logs`);

	const appId = $derived(page.params.id || '');
	const deploymentId = $derived(page.params.deploymentId || '');
</script>

<div class="mx-auto max-w-6xl">
	<LogViewer
		kind="deployment"
		{appId}
		{deploymentId}
		title="Deployment Logs"
		description={`Build output for deployment #${deploymentId}.`}
		{downloadName}
	/>
</div>
