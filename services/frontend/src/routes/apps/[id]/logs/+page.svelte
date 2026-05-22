<script lang="ts">
	import { page } from '$app/state';
	import { writable } from 'svelte/store';
	import LogViewer from '$lib/components/log-viewer.svelte';
	import { getAppContext } from '$lib/contexts/app-context';

	const appContext = getAppContext();
	const detailsStore = appContext?.details ?? writable(null);

	const appName = $derived($detailsStore?.app.appName || 'application');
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
