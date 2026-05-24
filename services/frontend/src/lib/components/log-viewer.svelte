<script lang="ts">
	import { onDestroy, onMount } from 'svelte';
	import { fetchEventSource } from '@microsoft/fetch-event-source';
	import { toast } from 'svelte-sonner';
	import { getAccessToken } from '$lib/auth/token';
	import {
		getAppLogs,
		getAppLogsStreamUrl,
		getDeploymentLogs,
		getDeploymentLogsStreamUrl
	} from '$lib/api/apps';
	import { Button } from '$lib/components/ui/button';
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import * as Select from '$lib/components/ui/select';
	import {
		Activity,
		Clock,
		Download,
		LoaderCircle,
		Play,
		Square,
		Terminal,
		Trash2
	} from 'lucide-svelte';

	interface Props {
		kind?: 'app' | 'deployment';
		appId: string;
		deploymentId?: string;
		title?: string;
		description?: string;
		downloadName?: string;
		enableTimeRange?: boolean;
	}

	let {
		kind = 'app',
		appId,
		deploymentId,
		title = 'Logs',
		description = '',
		downloadName = 'logs',
		enableTimeRange = false
	}: Props = $props();

	const timeRanges = [
		{ value: '300', label: 'Last 5 minutes', tail: 100 },
		{ value: '900', label: 'Last 15 minutes', tail: 200 },
		{ value: '1800', label: 'Last 30 minutes', tail: 300 },
		{ value: '3600', label: 'Last 1 hour', tail: 500 }
	];

	let selectedTimeRange = $state(timeRanges[0].value);
	let logs = $state<string[]>([]);
	let loading = $state(true);
	let streaming = $state(false);
	let logContainer = $state<HTMLDivElement | null>(null);
	let controller: AbortController | null = null;

	const maxLines = $derived(kind === 'deployment' ? 10000 : 5000);

	const loadLogs = async () => {
		const token = getAccessToken();
		if (!token) {
			toast.error('Authentication required to view logs.');
			loading = false;
			return;
		}

		loading = true;
		try {
			if (kind === 'app') {
				const range = timeRanges.find((r) => r.value === selectedTimeRange);
				const tail = range?.tail ?? 100;
				logs = await getAppLogs(token, appId, tail, parseInt(selectedTimeRange));
			} else if (deploymentId) {
				logs = await getDeploymentLogs(token, appId, deploymentId);
			}
		} catch (err) {
			const message = err instanceof Error ? err.message : 'Failed to load logs';
			toast.error(message);
		} finally {
			loading = false;
		}
	};

	const startStreaming = async () => {
		const token = getAccessToken();
		if (!token) {
			toast.error('Authentication required to stream logs.');
			return;
		}

		const streamUrl =
			kind === 'deployment' && deploymentId
				? getDeploymentLogsStreamUrl(appId, deploymentId)
				: `${getAppLogsStreamUrl(appId)}?tail=50`;

		streaming = true;
		controller = new AbortController();

		try {
			await fetchEventSource(streamUrl, {
				headers: {
					Authorization: `Bearer ${token}`,
					Accept: 'text/event-stream'
				},
				signal: controller.signal,
				onmessage(ev) {
					if (!ev.data) return;

					if (logs.length > 0 && logs[logs.length - 1] === ev.data) return;

					logs.push(ev.data);

					if (logs.length > maxLines) {
						logs = logs.slice(logs.length - maxLines);
					}
				},
				onerror(err) {
					if (err.name !== 'AbortError') {
						toast.error(`Log stream error: ${err.message}`);
					}
					console.warn('Log stream connection dropped, attempting to reconnect...', err);
				},
				onclose() {
					streaming = false;
				}
			});
		} catch (err) {
			if (err instanceof Error && err.name !== 'AbortError') {
				toast.error(`Log stream disconnected: ${err.message}`);
			}
			streaming = false;
		}
	};

	const stopStreaming = () => {
		if (controller) {
			controller.abort();
			controller = null;
		}
		streaming = false;
	};

	const clearLogs = () => {
		logs = [];
	};

	const downloadLogs = () => {
		if (!logs.length) return;
		const blob = new Blob([logs.join('\n')], { type: 'text/plain' });
		const url = URL.createObjectURL(blob);
		const a = document.createElement('a');
		a.href = url;
		a.download = `${downloadName}.txt`;
		a.click();
		URL.revokeObjectURL(url);
	};

	const getLogParts = (line: string) => {
		return line.split(/(\s+)/).map((part, index) => {
			const upperPart = part.toUpperCase();
			let className = '';
			if (upperPart.includes('ERROR') || upperPart.includes('FAILED')) {
				className = 'text-destructive font-semibold';
			} else if (upperPart.includes('WARN')) {
				className = 'text-chart-4 font-semibold';
			} else if (upperPart.includes('INFO')) {
				className = 'text-blue-600 font-semibold dark:text-blue-400';
			} else if (upperPart.includes('SUCCESS') || upperPart.includes('OK')) {
				className = 'text-chart-5 font-semibold';
			} else if (/^\d{4}-\d{2}-\d{2}/.test(part) || /^\d{2}:\d{2}:\d{2}/.test(part)) {
				className = 'text-muted-foreground font-medium';
			}
			return { text: part, className, key: `${index}-${part}` };
		});
	};

	$effect(() => {
		if (enableTimeRange && kind === 'app') {
			loadLogs();
		}
	});

	$effect(() => {
		if (logs.length && logContainer) {
			requestAnimationFrame(() => {
				if (!logContainer) return;

				const isAtBottom =
					logContainer.scrollHeight - logContainer.scrollTop - logContainer.clientHeight < 50;

				if (isAtBottom) {
					logContainer.scrollTop = logContainer.scrollHeight;
				}
			});
		}
	});

	onMount(() => {
		if (!enableTimeRange || kind !== 'app') {
			loadLogs();
		}
	});

	onDestroy(() => {
		stopStreaming();
	});
</script>

<div class="space-y-4">
	<div class="flex flex-wrap items-center justify-between gap-3">
		<div class="flex items-center gap-3">
			<Terminal class="h-5 w-5 text-muted-foreground" />
			<div>
				<h2 class="text-lg font-semibold text-foreground">{title}</h2>
				{#if description}
					<p class="text-xs text-muted-foreground">{description}</p>
				{/if}
			</div>
		</div>
		<div class="flex flex-wrap items-center gap-2">
			{#if enableTimeRange}
				<Select.Root type="single" bind:value={selectedTimeRange}>
					<Select.Trigger class="w-44" size="sm">
						<Clock class="mr-2 h-4 w-4" />
						{timeRanges.find((r) => r.value === selectedTimeRange)?.label}
					</Select.Trigger>
					<Select.Content>
						{#each timeRanges as range (range.value)}
							<Select.Item value={range.value} label={range.label}>{range.label}</Select.Item>
						{/each}
					</Select.Content>
				</Select.Root>
			{/if}
			<Button variant="outline" size="sm" onclick={clearLogs} disabled={logs.length === 0}>
				<Trash2 class="mr-2 h-4 w-4" />
				Clear
			</Button>
			<Button variant="outline" size="sm" onclick={downloadLogs} disabled={logs.length === 0}>
				<Download class="mr-2 h-4 w-4" />
				Download
			</Button>
			{#if streaming}
				<Button variant="destructive" size="sm" onclick={stopStreaming}>
					<Square class="mr-2 h-4 w-4 fill-current" />
					Stop
				</Button>
			{:else}
				<Button variant="default" size="sm" onclick={startStreaming}>
					<Play class="mr-2 h-4 w-4 fill-current" />
					Stream
				</Button>
			{/if}
		</div>
	</div>

	<Card class="overflow-hidden border-border/60 bg-background/70 py-0 shadow-sm backdrop-blur">
		<CardHeader class="border-b border-border/60 bg-muted/30 py-6">
			<div class="flex items-center justify-between">
				<div class="space-y-1">
					<CardTitle class="text-base font-semibold">{title}</CardTitle>
					{#if description}
						<CardDescription class="text-xs">{description}</CardDescription>
					{/if}
				</div>
				{#if streaming}
					<div
						class="flex items-center gap-2 rounded-full border border-chart-5/30 bg-chart-5/10 px-3 py-1 text-[10px] font-bold tracking-wider text-chart-5 uppercase"
					>
						<Activity class="h-3 w-3 animate-pulse" />
						Live Streaming
					</div>
				{/if}
			</div>
		</CardHeader>
		<CardContent class="p-0">
			<div
				bind:this={logContainer}
				class="h-[70vh] overflow-y-auto bg-background px-4 py-6 font-mono text-[14px] leading-relaxed text-foreground selection:bg-primary/20"
			>
				{#if loading}
					<div class="flex h-full flex-col items-center justify-center gap-3 text-muted-foreground">
						<LoaderCircle class="h-8 w-8 animate-spin text-primary" />
						<p class="text-sm font-medium">Loading logs...</p>
					</div>
				{:else if logs.length === 0}
					<div class="flex h-full flex-col items-center justify-center gap-2">
						<Terminal class="h-8 w-8 text-muted-foreground/30" />
						<p class="text-sm text-muted-foreground italic">No output recorded.</p>
					</div>
				{:else}
					<div class="flex flex-col">
						{#each logs as log, i (i)}
							<div
								class="group flex gap-4 border-l-4 border-transparent px-2 py-0.5 transition-colors hover:border-border hover:bg-muted/50"
							>
								<span
									class="w-10 shrink-0 text-right font-mono text-muted-foreground/50 select-none group-hover:text-muted-foreground"
								>
									{i + 1}
								</span>
								<span class="tracking-tight break-all whitespace-pre-wrap antialiased">
									{#each getLogParts(log) as part, pi (`${pi}-${part.text}`)}
										<span class={part.className}>{part.text}</span>
									{/each}
								</span>
							</div>
						{/each}
					</div>
				{/if}
			</div>
		</CardContent>
	</Card>
</div>
