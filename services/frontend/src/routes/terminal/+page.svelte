<script lang="ts">
	import { onMount, onDestroy } from 'svelte';
	import { page } from '$app/state';
	import { Terminal } from '@xterm/xterm';
	import { AttachAddon } from '@xterm/addon-attach';
	import { FitAddon } from '@xterm/addon-fit';
	import { Terminal as TerminalIcon, ShieldAlert, WifiOff, RefreshCw } from 'lucide-svelte';
	import '@xterm/xterm/css/xterm.css';
	import { getAppSshUrl } from '$lib/api/apps';
	import { createApiClient } from '$lib/api/client';

	const initialConnectionUrl = $derived(page.url.searchParams.get('connectionUrl') || '');
	const appId = $derived(page.url.searchParams.get('appId') || '');

	let status = $state<'connecting' | 'connected' | 'disconnected' | 'error'>('connecting');
	let errorMessage = $state('');
	let currentConnectionUrl = $derived(initialConnectionUrl);

	let terminalElement = $state<HTMLDivElement | null>(null);
	let term: Terminal | null = null;
	let ws: WebSocket | null = null;
	let fitAddon: FitAddon | null = null;

	const handleResize = () => {
		if (fitAddon) {
			try {
				fitAddon.fit();
			} catch (err) {
				console.warn('Xterm fit addon failed on resize:', err);
			}
		}
	};

	async function connect() {
		status = 'connecting';
		errorMessage = '';

		// If we have an appId, always try to get a fresh connection URL to avoid "Token already used"
		if (appId) {
			try {
				const api = createApiClient(fetch);
				const { connectionUrl } = await getAppSshUrl(api, appId);
				currentConnectionUrl = connectionUrl;
			} catch (err) {
				console.error('Failed to get fresh SSH URL:', err);
				status = 'error';
				errorMessage = (err as Error).message || 'Failed to refresh terminal token.';
				return;
			}
		}

		const targetUrl = currentConnectionUrl || initialConnectionUrl;

		if (!targetUrl) {
			status = 'error';
			errorMessage = 'Missing connection URL parameter in URL query string.';
			return;
		}

		// Cleanup existing session if any
		if (ws) ws.close();
		if (term) {
			term.dispose();
			term = null;
		}

		try {
			const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
			const host = window.location.host;
			const proxyUrl = `${proto}//${host}/ws-terminal?target=${encodeURIComponent(targetUrl)}`;

			ws = new WebSocket(proxyUrl);

			term = new Terminal({
				theme: {
					background: '#09090b', // Slate 950 / Zinc 950
					foreground: '#f4f4f5', // Zinc 100
					cursor: '#f4f4f5',
					black: '#09090b',
					red: '#ef4444',
					green: '#22c55e',
					yellow: '#eab308',
					blue: '#3b82f6',
					magenta: '#a855f7',
					cyan: '#06b6d4',
					white: '#f4f4f5',
					brightBlack: '#71717a',
					brightRed: '#fca5a5',
					brightGreen: '#86efac',
					brightYellow: '#fef08a',
					brightBlue: '#93c5fd',
					brightMagenta: '#c084fc',
					brightCyan: '#67e8f9',
					brightWhite: '#ffffff'
				},
				fontFamily: 'JetBrains Mono, Fira Code, Courier New, monospace',
				fontSize: 14,
				cursorBlink: true,
				cursorStyle: 'block',
				scrollback: 2000,
				lineHeight: 1.2
			});

			fitAddon = new FitAddon();
			term.loadAddon(fitAddon);

			ws.onopen = () => {
				status = 'connected';
				if (term && ws) {
					const attachAddon = new AttachAddon(ws);
					term.loadAddon(attachAddon);
					if (terminalElement) {
						term.open(terminalElement);
						setTimeout(() => {
							try {
								fitAddon?.fit();
							} catch {
								/* empty */
							}
						}, 100);
						term.focus();
					}
				}
			};

			ws.onerror = (err) => {
				console.error('WebSocket error:', err);
				status = 'error';
				errorMessage = 'Could not establish connection to terminal gateway backend.';
			};

			ws.onclose = (event) => {
				if (status !== 'error') {
					status = 'disconnected';
				}
				term?.write(
					`\r\n\r\n\x1b[33m[Session closed: ${event.code} ${event.reason || 'No reason provided'}]\x1b[0m\r\n`
				);
			};
		} catch (err: unknown) {
			console.error('Terminal initialization failed:', err);
			status = 'error';
			errorMessage = (err as Error).message || 'Failed to initialize connection.';
		}
	}

	onMount(() => {
		connect();
		window.addEventListener('resize', handleResize);
	});

	onDestroy(() => {
		window.removeEventListener('resize', handleResize);
		if (ws) {
			ws.close();
		}
		if (term) {
			term.dispose();
		}
	});
</script>

<div class="mx-auto w-full max-w-6xl space-y-6">
	<!-- Glassmorphic Header -->
	<div class="rounded-xl border border-border/60 bg-card/70 p-5 shadow-xs backdrop-blur">
		<div class="flex flex-wrap items-center justify-between gap-4">
			<div class="flex items-center gap-3">
				<div class="rounded-lg bg-zinc-900 p-2 text-zinc-100 dark:bg-zinc-800">
					<TerminalIcon class="h-6 w-6" />
				</div>
				<div>
					<h1 class="text-2xl font-semibold text-foreground">Interactive Shell</h1>
					<p class="text-xs text-muted-foreground">Direct connection to your application.</p>
				</div>
			</div>

			<!-- Status Badge & Controls -->
			<div class="flex items-center gap-3">
				{#if status === 'connecting'}
					<span
						class="flex items-center gap-1.5 rounded-full border border-blue-500/20 bg-blue-500/10 px-3 py-1 text-xs font-semibold text-blue-500"
					>
						<RefreshCw class="h-3 w-3 animate-spin" />
						Connecting
					</span>
				{:else if status === 'connected'}
					<span
						class="flex items-center gap-1.5 rounded-full border border-emerald-500/20 bg-emerald-500/10 px-3 py-1 text-xs font-semibold text-emerald-500"
					>
						<span class="relative flex h-2 w-2">
							<span
								class="absolute inline-flex h-full w-full animate-ping rounded-full bg-emerald-400 opacity-75"
							></span>
							<span class="relative inline-flex h-2 w-2 rounded-full bg-emerald-500"></span>
						</span>
						Connected
					</span>
				{:else if status === 'disconnected'}
					<span
						class="flex items-center gap-1.5 rounded-full border border-amber-500/20 bg-amber-500/10 px-3 py-1 text-xs font-semibold text-amber-500"
					>
						<WifiOff class="h-3.5 w-3.5" />
						Disconnected
					</span>
				{:else}
					<span
						class="flex items-center gap-1.5 rounded-full border border-rose-500/20 bg-rose-500/10 px-3 py-1 text-xs font-semibold text-rose-500"
					>
						<ShieldAlert class="h-3.5 w-3.5" />
						Error
					</span>
				{/if}

				<button
					onclick={connect}
					class="flex items-center gap-2 rounded-lg border border-border bg-card px-3.5 py-1.5 text-xs font-semibold text-foreground transition-colors hover:bg-accent"
					disabled={!initialConnectionUrl && !appId}
				>
					<RefreshCw class="h-3 w-3" />
					Reconnect
				</button>
			</div>
		</div>
	</div>

	<!-- Terminal Canvas Container -->
	<div class="rounded-xl border border-border/60 bg-[#09090b] p-5 shadow-lg backdrop-blur">
		{#if !initialConnectionUrl && !appId}
			<div class="flex flex-col items-center justify-center space-y-4 py-20 text-center">
				<ShieldAlert class="h-12 w-12 text-rose-500" />
				<div class="space-y-1">
					<h3 class="text-lg font-semibold text-foreground">Connection URL Not Specified</h3>
					<p class="max-w-sm text-sm text-muted-foreground">
						Please provide a <code class="rounded bg-muted px-1 py-0.5">connectionUrl</code> query parameter
						in the URL.
					</p>
				</div>
			</div>
		{:else if status === 'error'}
			<div class="flex flex-col items-center justify-center space-y-4 py-20 text-center">
				<ShieldAlert class="h-12 w-12 text-rose-500" />
				<div class="space-y-1">
					<h3 class="text-lg font-semibold text-foreground">Connection Failure</h3>
					<p class="max-w-sm text-sm text-muted-foreground">
						{errorMessage}
					</p>
				</div>
				<button
					onclick={connect}
					class="mt-2 rounded-lg bg-primary px-4 py-2 text-sm font-semibold text-primary-foreground shadow transition-colors hover:bg-primary/95"
				>
					Retry Connection
				</button>
			</div>
		{:else}
			<!-- Dynamic XTerm rendering element -->
			<div class="relative w-full overflow-hidden">
				<div bind:this={terminalElement} class="h-150 min-h-100 w-full"></div>
			</div>
		{/if}
	</div>
</div>

<style>
	/* Custom styling to ensure the terminal fills its container nicely and padding is perfect */
	:global(.xterm) {
		padding: 4px;
	}
	:global(.xterm-viewport) {
		/* Beautiful custom scrollbars matching dark mode */
		&::-webkit-scrollbar {
			width: 8px;
			height: 8px;
		}
		&::-webkit-scrollbar-track {
			background: transparent;
		}
		&::-webkit-scrollbar-thumb {
			background: rgba(255, 255, 255, 0.15);
			border-radius: 4px;
		}
		&::-webkit-scrollbar-thumb:hover {
			background: rgba(255, 255, 255, 0.3);
		}
	}
</style>
