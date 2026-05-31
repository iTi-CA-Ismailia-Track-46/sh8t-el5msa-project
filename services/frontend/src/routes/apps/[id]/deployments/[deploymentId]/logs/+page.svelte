<script lang="ts">
	import { page } from '$app/state';
	import LogViewer from '$lib/components/log-viewer.svelte';

	let { data } = $props();
	const details = $derived(data.details);

	const appName = $derived(details?.app.appName || 'app');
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
