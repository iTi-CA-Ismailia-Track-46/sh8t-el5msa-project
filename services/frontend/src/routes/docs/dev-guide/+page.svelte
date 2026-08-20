<script lang="ts">
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Label } from '$lib/components/ui/label';
	import { Key, ShieldAlert, Wrench, ClipboardCopy, Check } from 'lucide-svelte';

	let copiedKey = $state<string | null>(null);

	const copyCode = async (text: string, id: string) => {
		try {
			await navigator.clipboard.writeText(text);
			copiedKey = id;
			setTimeout(() => {
				if (copiedKey === id) copiedKey = null;
			}, 2000);
		} catch (err) {
			console.error(err);
		}
	};
</script>

<svelte:head>
	<title>Developer Guide | Sh8t El5msa Platform Docs</title>
</svelte:head>

<div class="space-y-8">
	<!-- Header -->
	<div class="space-y-2">
		<h1
			class="bg-gradient-to-r from-foreground via-foreground to-foreground/80 bg-clip-text text-2xl font-bold tracking-tight text-transparent lg:text-3xl"
		>
			Code Maintainer Guide
		</h1>
		<p class="max-w-4xl text-base leading-relaxed text-muted-foreground/90">
			Technical guide for code owners detailing microservices setups, token routing, secure shell
			tickets, and Loki aggregators.
		</p>
	</div>

	<!-- 1. Local Development Setup -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-1.5 pb-3">
			<CardTitle class="flex items-center gap-2.5 text-lg font-bold text-foreground">
				<Wrench class="h-5 w-5 text-indigo-500" />
				Running the Stack Locally
			</CardTitle>
			<CardDescription class="text-sm text-muted-foreground/85"
				>Maintainer local coordination dependencies and setup endpoints.</CardDescription
			>
		</CardHeader>
		<CardContent
			class="space-y-6 text-base leading-relaxed text-muted-foreground/90 lg:text-[17px]"
		>
			<p>
				To run the complete platform locally, boot service components in separate shell
				environments:
			</p>

			<div class="space-y-5 pt-2">
				<!-- CRUD (Spring Boot) -->
				<div class="space-y-2">
					<h4 class="flex items-center gap-2 text-[15.5px] font-bold text-foreground">
						<span
							class="flex h-5 w-5 items-center justify-center rounded-md bg-orange-500/10 text-[11px] font-bold text-orange-500"
							>JAVA</span
						>
						1. CRUD Service (Spring Boot) — Port 8080
					</h4>
					<p class="pl-7 text-[14.5px] leading-relaxed text-muted-foreground">
						Requires a local PostgreSQL instance. Runs standard JPA controllers and coordinates
						configurations.
					</p>
					<pre
						class="ml-7 rounded-lg border border-border/40 bg-muted/20 p-3 font-mono text-[13px] text-foreground"><code
							>./mvnw spring-boot:run</code
						></pre>
				</div>

				<!-- Auth Service (Go) -->
				<div class="space-y-2">
					<h4 class="flex items-center gap-2 text-[15.5px] font-bold text-foreground">
						<span
							class="flex h-5 w-5 items-center justify-center rounded-md bg-emerald-500/10 text-[11px] font-bold text-emerald-500"
							>GO</span
						>
						2. Auth Service (Go/Chi) — Port 8000
					</h4>
					<p class="pl-7 text-[14.5px] leading-relaxed text-muted-foreground">
						Simulates institutional ASP.NET login scraping and issues access JWT tokens.
					</p>
					<pre
						class="ml-7 rounded-lg border border-border/40 bg-muted/20 p-3 font-mono text-[13px] text-foreground"><code
							>go run cmd/auth/main.go</code
						></pre>
				</div>

				<!-- Terminal Service (Bun) -->
				<div class="space-y-2">
					<h4 class="flex items-center gap-2 text-[15.5px] font-bold text-foreground">
						<span
							class="flex h-5 w-5 items-center justify-center rounded-md bg-yellow-500/10 text-[11px] font-bold text-yellow-500"
							>JS</span
						>
						3. Terminal Service (Bun/Hono) — Port 3002
					</h4>
					<p class="pl-7 text-[14.5px] leading-relaxed text-muted-foreground">
						WebSocket terminal gateway that connects to Kubernetes pods via the Node.js Client Exec
						stream.
					</p>
					<pre
						class="ml-7 rounded-lg border border-border/40 bg-muted/20 p-3 font-mono text-[13px] text-foreground"><code
							>bun run src/terminal.ts</code
						></pre>
				</div>

				<!-- Rust Axum Engine -->
				<div class="space-y-2">
					<h4 class="flex items-center gap-2 text-[15.5px] font-bold text-foreground">
						<span
							class="flex h-5 w-5 items-center justify-center rounded-md bg-red-500/10 text-[11px] font-bold text-red-500"
							>RUST</span
						>
						4. Momiji Deployment Engine (Rust/Axum) — Port 6969
					</h4>
					<p class="pl-7 text-[14.5px] leading-relaxed text-muted-foreground">
						Tokio background compile jobs (Kaniko) and Kubernetes StatefulSets allocator.
					</p>
					<pre
						class="ml-7 rounded-lg border border-border/40 bg-muted/20 p-3 font-mono text-[13px] text-foreground"><code
							>cargo run --bin momiji</code
						></pre>
				</div>

				<!-- Frontend (SvelteKit) -->
				<div class="space-y-2">
					<h4 class="flex items-center gap-2 text-[15.5px] font-bold text-foreground">
						<span
							class="flex h-5 w-5 items-center justify-center rounded-md bg-indigo-500/10 text-[11px] font-bold text-indigo-500"
							>SVELTE</span
						>
						5. Dashboard Client (SvelteKit) — Port 5173
					</h4>
					<p class="pl-7 text-[14.5px] leading-relaxed text-muted-foreground">
						Vite web dashboard dev server incorporating UI cards and the xterm.js attach sockets
						layout.
					</p>
					<pre
						class="ml-7 rounded-lg border border-border/40 bg-muted/20 p-3 font-mono text-[13px] text-foreground"><code
							>bun run dev</code
						></pre>
				</div>
			</div>
		</CardContent>
	</Card>

	<!-- 2. Security Details -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-indigo-500/10 dark:bg-indigo-500/5"
			>
				<Key class="h-6 w-6 text-indigo-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>Internal Security & JWT Ticket Allocation</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80"
					>Securing dynamic terminal WebSocket tunnels and cross-service APIs.</CardDescription
				>
			</div>
		</CardHeader>
		<CardContent
			class="space-y-4 text-base leading-relaxed text-muted-foreground/90 lg:text-[17px]"
		>
			<h4 class="text-lg font-bold text-foreground">Single-Use WebSocket Tickets</h4>
			<p>
				To secure console execution pipelines without exposing permanent cluster credentials to the
				client, the terminal connects using single-use verification tokens:
			</p>
			<ol class="list-inside list-decimal space-y-3 pl-2 text-[15px]">
				<li>
					The Frontend requests a terminal execution token from Spring Boot CRUD using bearer
					headers.
				</li>
				<li>
					CRUD validates session coordinates and requests a ticket from the Terminal Service on its
					internal admin channel.
				</li>
				<li>
					Terminal Service generates a single-use JWT encrypted with <code>TERMINAL_SECRET</code> (expiring
					in 30 seconds), mapped to the target pod name and namespace, and returns it to CRUD.
				</li>
				<li>
					CRUD pushes the token to the client. The Frontend immediately triggers the WebSocket
					handshakes: <code>/terminal?token=...</code>.
				</li>
				<li>
					Terminal Service upgrades the socket, parses the claim coordinates, and establishes the
					Exec stream. The token is blacklisted immediately, preventing replay attacks.
				</li>
			</ol>
		</CardContent>
	</Card>

	<!-- 3. Troubleshooting aggregators -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-yellow-500/10 dark:bg-yellow-500/5"
			>
				<ShieldAlert class="h-6 w-6 text-yellow-600" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>Traceability Protocols & Aggregation</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80"
					>Tracing errors across Java, Rust, and Go services using Loki query keys.</CardDescription
				>
			</div>
		</CardHeader>
		<CardContent
			class="space-y-4 text-base leading-relaxed text-muted-foreground/90 lg:text-[17px]"
		>
			<p>
				The platform propagates a unified <code>x-correlation-id</code> header across all internal HTTP
				calls. If a pipeline job fails or a database instance fails to provision, developers can extract
				the correlation key from the response and query Loki to see log traces across all microservices:
			</p>

			<div class="space-y-3 pt-3">
				<div class="flex items-center justify-between text-[15px] font-semibold text-foreground">
					<Label class="text-[15px] font-bold text-foreground">Loki Query Pattern (LogQL):</Label>
					<button
						class="flex items-center gap-1.5 text-xs font-medium text-muted-foreground transition-colors hover:text-foreground"
						onclick={() =>
							copyCode(
								'{app=~"crud|momiji|terminal"} | json | correlationId="550e8400-e29b-41d4-a716-446655440000"',
								'loki-query'
							)}
					>
						{#if copiedKey === 'loki-query'}
							<Check class="h-4 w-4 text-emerald-500" />
							Copied!
						{:else}
							<ClipboardCopy class="h-4 w-4" />
							Copy
						{/if}
					</button>
				</div>
				<pre
					class="overflow-x-auto rounded-lg border border-border/40 bg-muted/10 p-4.5 font-mono text-sm text-foreground">
<code
						>{'{app=~"crud|momiji|terminal"} | json | correlationId="550e8400-e29b-41d4-a716-446655440000"'}</code
					></pre>
			</div>
		</CardContent>
	</Card>
</div>
