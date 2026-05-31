<script lang="ts">
	import { page } from '$app/state';
	import LogViewer from '$lib/components/log-viewer.svelte';

	let { data } = $props();
	const details = $derived(data.details);

	const appName = $derived(details?.app.appName || 'application');
	const downloadName = $derived(`${appName}-logs`);

	const appId = $derived(page.params.id || '');
</script>

<div class="mx-auto max-w-6xl">
	<LogViewer
		kind="app"
		{appId}
		title="Application Logs"
		description={`Runtime output for ${appName}.`}
		{downloadName}
		enableTimeRange={true}
	/>
</div>
