<script lang="ts">
	import { onMount, onDestroy } from 'svelte';
	import { page } from '$app/state';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { getAccessToken } from '$lib/auth/token';
	import { getAppDetails, getAppLogs } from '$lib/api/apps';
	import { Button } from '$lib/components/ui/button';
	import * as Select from '$lib/components/ui/select';
	import {
		Card,
		CardContent,
		CardHeader,
		CardTitle,
		CardDescription
	} from '$lib/components/ui/card';
	import { Separator } from '$lib/components/ui/separator';
	import {
		ArrowLeft,
		Play,
		Square,
		Download,
		Trash2,
		LoaderCircle,
		Terminal,
		Activity,
		Clock
	} from 'lucide-svelte';
	import { fetchEventSource } from '@microsoft/fetch-event-source';
	import type { components } from '$lib/types/generated';

	let appId = page.params.id as string;
	let appDetails = $state<components['schemas']['AppDetailsDto'] | null>(null);
	let logs = $state<string[]>([]);
	let loading = $state(true);
	let streaming = $state(false);
	let error = $state('');
	let logContainer = $state<HTMLDivElement | null>(null);

	let selectedTimeRange = $state('300');
	const timeRanges = [
		{ value: '300', label: 'Last 5 minutes', tail: 100 },
		{ value: '900', label: 'Last 15 minutes', tail: 200 },
		{ value: '1800', label: 'Last 30 minutes', tail: 300 },
		{ value: '3600', label: 'Last 1 hour', tail: 500 }
	];

	let controller: AbortController | null = null;

	const fetchLogs = async (sinceSeconds: number) => {
		const token = getAccessToken();
		if (!token) return;

		const range = timeRanges.find((r) => r.value === sinceSeconds.toString());
		const tail = range ? range.tail : 100;

		loading = true;
		error = '';
		try {
			logs = await getAppLogs(token, appId, tail, sinceSeconds);
		} catch (err: any) {
			error = err.message || 'Failed to load app logs';
		} finally {
			loading = false;
		}
	};

	const loadInitialData = async () => {
		const token = getAccessToken();
		if (!token) {
			await goto(resolve('/login'));
			return;
		}

		try {
			appDetails = await getAppDetails(token, appId);
		} catch (err: any) {
			error = err.message || 'Failed to load app details';
		}
	};

	const startStreaming = async () => {
		const token = getAccessToken();
		if (!token) return;

		streaming = true;
		error = '';
		controller = new AbortController();

		try {
			await fetchEventSource(`/api/apps/${appId}/logs/stream?tail=50`, {
				headers: {
					Authorization: `Bearer ${token}`,
					Accept: 'text/event-stream'
				},
				signal: controller.signal,
				onmessage(ev) {
					if (ev.data) {
						// Simple deduplication: don't add if it's the same as the last line
						// This helps with the 'tail' buffer overlapping with current logs
						if (logs.length > 0 && logs[logs.length - 1] === ev.data) {
							return;
						}

						// More robust: check last 50 lines if tail is 50
						const lastFew = logs.slice(-50);
						if (lastFew.includes(ev.data)) {
							return;
						}

						logs = [...logs, ev.data];
						if (logs.length > 5000) logs = logs.slice(-5000);
					}
				},
				onerror(err) {
					if (err.name !== 'AbortError') {
						error = 'Log stream error: ' + err.message;
					}
					throw err;
				},
				onclose() {
					streaming = false;
				}
			});
		} catch (err: any) {
			if (err.name !== 'AbortError') {
				error = 'Log stream disconnected: ' + err.message;
				streaming = false;
			}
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
		const blob = new Blob([logs.join('\n')], { type: 'text/plain' });
		const url = URL.createObjectURL(blob);
		const a = document.createElement('a');
		a.href = url;
		a.download = `${appDetails?.app.appName || 'app'}-logs.txt`;
		a.click();
		URL.revokeObjectURL(url);
	};

	$effect(() => {
		if (logs.length && logContainer) {
			setTimeout(() => {
				if (logContainer) {
					logContainer.scrollTop = logContainer.scrollHeight;
				}
			}, 0);
		}
	});

	$effect(() => {
		fetchLogs(parseInt(selectedTimeRange));
	});

	onMount(() => {
		loadInitialData();
	});

	onDestroy(() => {
		stopStreaming();
	});

	const formatLogLine = (line: string) => {
		const parts = line.split(/(\s+)/);
		return parts
			.map((part) => {
				const upperPart = part.toUpperCase();
				if (upperPart.includes('ERROR') || upperPart.includes('FAILED')) {
					return `<span class="text-destructive font-bold">${part}</span>`;
				}
				if (upperPart.includes('WARN')) {
					return `<span class="text-chart-4 font-bold">${part}</span>`;
				}
				if (upperPart.includes('INFO')) {
					return `<span class="text-blue-600 font-bold">${part}</span>`;
				}
				if (upperPart.includes('SUCCESS') || upperPart.includes('OK')) {
					return `<span class="text-chart-5 font-bold">${part}</span>`;
				}
				if (/^\d{4}-\d{2}-\d{2}/.test(part) || /^\d{2}:\d{2}:\d{2}/.test(part)) {
					return `<span class="text-muted-foreground font-medium">${part}</span>`;
				}
				return part;
			})
			.join('');
	};
</script>

<div class="mx-auto max-w-6xl space-y-6">
	<!-- Header Section -->
	<div class="flex items-center justify-between">
		<div class="flex items-center gap-4">
			<Button variant="ghost" size="sm" onclick={() => goto(resolve(`/apps/${appId}`))}>
				<ArrowLeft class="mr-2 h-4 w-4" />
				Back to App
			</Button>
			<Separator orientation="vertical" class="h-6" />
			<div class="flex items-center gap-2">
				<Terminal class="h-5 w-5 text-muted-foreground" />
				<h1 class="text-xl font-bold tracking-tight">Application Logs</h1>
			</div>
		</div>

		<div class="flex items-center gap-2">
			<Select.Root type="single" bind:value={selectedTimeRange}>
				<Select.Trigger class="w-45" size="sm">
					<Clock class="mr-2 h-4 w-4" />
					{timeRanges.find((r) => r.value === selectedTimeRange)?.label}
				</Select.Trigger>
				<Select.Content>
					{#each timeRanges as range}
						<Select.Item value={range.value} label={range.label}>{range.label}</Select.Item>
					{/each}
				</Select.Content>
			</Select.Root>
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

	{#if error}
		<Card class="border-destructive/50 bg-destructive/10">
			<CardContent class="pt-6 text-sm font-medium text-destructive">
				{error}
			</CardContent>
		</Card>
	{/if}

	<!-- Main Log View -->
	<Card class="overflow-hidden border-border shadow-sm">
		<CardHeader class="border-b border-border bg-muted/30 py-4">
			<div class="flex items-center justify-between">
				<div class="space-y-1">
					<CardTitle class="text-base font-semibold"
						>{appDetails?.app.appName || 'Loading...'}</CardTitle
					>
					<CardDescription class="text-xs">Displaying build and runtime output</CardDescription>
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
						<p class="text-sm font-medium">Connecting to log stream...</p>
					</div>
				{:else if logs.length === 0}
					<div class="flex h-full flex-col items-center justify-center gap-2">
						<Terminal class="h-8 w-8 text-muted-foreground/30" />
						<p class="text-sm text-muted-foreground italic">No output recorded.</p>
					</div>
				{:else}
					<div class="flex flex-col">
						{#each logs as log, i}
							<div
								class="group flex gap-4 border-l-4 border-transparent px-2 py-0.5 transition-colors hover:border-border hover:bg-muted/50"
							>
								<span
									class="w-10 shrink-0 text-right font-mono text-muted-foreground/50 select-none group-hover:text-muted-foreground"
								>
									{i + 1}
								</span>
								<span class="tracking-tight break-all whitespace-pre-wrap antialiased"
									>{@html formatLogLine(log)}</span
								>
							</div>
						{/each}
					</div>
				{/if}
			</div>
		</CardContent>
	</Card>
</div>

<style>
	div::-webkit-scrollbar {
		width: 10px;
	}
	div::-webkit-scrollbar-track {
		background-color: transparent;
	}
	div::-webkit-scrollbar-thumb {
		background-color: var(--color-border);
		border-radius: 5px;
		border: 2px solid var(--color-background);
	}
	div::-webkit-scrollbar-thumb:hover {
		background-color: var(--color-muted-foreground);
	}
</style>
