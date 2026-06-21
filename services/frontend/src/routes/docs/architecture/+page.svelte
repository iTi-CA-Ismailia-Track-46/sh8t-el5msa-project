<script lang="ts">
	import { renderMermaidSVG } from 'beautiful-mermaid';
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Layers, Network, Database, ShieldAlert } from 'lucide-svelte';

	const diagramCode = `
		graph TD
			Dev[Developer Browser] -->|1. REST / WebSockets| FE[SvelteKit Frontend]
			FE -->|2. Proxy Request| CRUD[Spring Boot CRUD Service]
			CRUD -->|3. Save State| DB[(PostgreSQL)]

			CRUD -->|4. Authenticate Request| Auth[Go Auth Service]
			Auth -->|5. Scrape HTML Form| ITI[apps.iti.gov.eg]

			CRUD -->|6. Trigger Deployment| Momiji[Rust Axum Engine]
			Momiji -->|7. Watch Pod / Build Jobs| K8s[Kubernetes API]
			Momiji -->|8. Sync Logs / HTML assets| S3[MinIO Storage S3]

			CRUD -->|9. Verify Repository Coordinates| GH[Bun GitHub Service]
			GH -->|10. Dispatch Webhooks| CRUD

			FE -->|11. WS /terminal?token=...| TS[Bun Terminal Service]
			TS -->|12. Attach TTY Channel| K8s

			classDef client fill:var(--client-fill),stroke:var(--client-stroke),stroke-width:2px
			classDef crud fill:var(--crud-fill),stroke:var(--crud-stroke),stroke-width:2px
			classDef terminal fill:var(--terminal-fill),stroke:var(--terminal-stroke),stroke-width:2px
			classDef k8s fill:var(--k8s-fill),stroke:var(--k8s-stroke),stroke-width:2px
			classDef pod fill:var(--pod-fill),stroke:var(--pod-stroke),stroke-width:2px
			classDef momiji fill:var(--momiji-fill),stroke:var(--momiji-stroke),stroke-width:2px
			classDef github fill:var(--github-fill),stroke:var(--github-stroke),stroke-width:2px
			classDef auth fill:var(--auth-fill),stroke:var(--auth-stroke),stroke-width:2px
			classDef iti fill:var(--iti-fill),stroke:var(--iti-stroke),stroke-width:2px

			class Dev,FE client
			class CRUD crud
			class TS terminal
			class K8s,S3 k8s
			class DB pod
			class Momiji momiji
			class GH github
			class Auth auth
			class ITI iti
	`;

	const svg = $derived.by(() => {
		const rawSvg = renderMermaidSVG(diagramCode, {
			bg: 'var(--color-card)',
			fg: 'var(--color-foreground)',
			line: 'var(--color-border)',
			border: 'var(--color-border)',
			accent: 'var(--color-primary)',
			muted: 'var(--color-muted-foreground)',
			surface: 'var(--color-muted)',
			transparent: true,
			nodeSpacing: 50,
			layerSpacing: 75,
			componentSpacing: 50,
			padding: 45
		});
		return rawSvg
			.replace(/@import url\('[^']+'\);/g, '')
			.replace("font-family: 'Inter', system-ui, sans-serif;", 'font-family: var(--font-sans);');
	});
</script>

<svelte:head>
	<title>System Architecture | Sh8t El5msa Platform Docs</title>
</svelte:head>

<div class="space-y-10">
	<!-- Header -->
	<div class="space-y-4">
		<h1
			class="bg-linear-to-r from-foreground via-foreground to-foreground/80 bg-clip-text text-3xl font-extrabold tracking-tight text-transparent lg:text-4xl"
		>
			System Architecture
		</h1>
		<p class="max-w-4xl text-xl leading-relaxed text-muted-foreground/90">
			The platform is designed as an event-driven, decoupled system of microservices, splitting
			state coordination, webhook verification, container operations, and secure live shells.
		</p>
	</div>

	<!-- High-Level Diagram Card -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-indigo-500/10 dark:bg-indigo-500/5"
			>
				<Network class="h-6 w-6 text-indigo-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>High-Level Service Interaction Topology</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80"
					>Visualizing endpoints connections, database interactions, and API proxy routing.</CardDescription
				>
			</div>
		</CardHeader>
		<CardContent class="space-y-6">
			<div class="mermaid-container rounded-lg border border-border/40 bg-muted/10 p-8 md:p-10">
				<div class="flex justify-center overflow-x-auto">
					<div class="flex min-w-212.5 justify-center py-8 text-center">
						<!-- eslint-disable-next-line svelte/no-at-html-tags -->
						{@html svg}
					</div>
				</div>
			</div>
			<p class="text-base leading-relaxed text-muted-foreground/95 lg:text-[17px]">
				This visual map details the path of developer requests: SvelteKit client actions proxy
				through the SvelteKit server backend, which uses Bearer JWT verification against the Go Auth
				service, coordinates application metadata via PostgreSQL databases, and deploys tasks
				directly into Kubernetes using Momiji.
			</p>
		</CardContent>
	</Card>

	<!-- Technical Sub-spec Grid -->
	<div class="grid gap-8 md:grid-cols-2">
		<!-- Database Specs -->
		<Card class="border-border/40 bg-card shadow-xs">
			<CardHeader class="space-y-2">
				<div
					class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-emerald-500/10 dark:bg-emerald-500/5"
				>
					<Database class="h-6 w-6 text-emerald-500" />
				</div>
				<div class="flex flex-col">
					<CardTitle class="text-2xl font-bold text-foreground">Data Persistence Layer</CardTitle>
					<CardDescription class="text-base text-muted-foreground/80"
						>Canonical databases and database mapping schemas.</CardDescription
					>
				</div>
			</CardHeader>
			<CardContent class="space-y-4 text-base leading-relaxed text-muted-foreground/90">
				<p>
					The canonical state of the system is managed by <strong class="text-foreground"
						>PostgreSQL</strong
					>, mounted as a cluster-internal StatefulSet volume. The <code>crud</code> microservice connects
					using JDBC/JPA with Hibernate schema creation controls.
				</p>
				<p>
					The schema maintains user details, applications specifications, current active deployments
					records, connected databases, and encrypted environment variables.
				</p>
				<div
					class="space-y-2 rounded-lg border border-border/40 bg-muted/20 p-4.5 font-mono text-[14px] leading-relaxed text-foreground/95"
				>
					<span class="font-bold text-foreground">Postgres Table Definitions:</span><br />
					<span>• apps : holds name, type, and deployment configs</span><br />
					<span>• deployments : maps correlation ids, statuses, and commit hashes</span><br />
					<span>• env_vars : encrypted key-value application configurations</span>
				</div>
			</CardContent>
		</Card>

		<!-- Namespace Allocation -->
		<Card class="border-border/40 bg-card shadow-xs">
			<CardHeader class="space-y-2">
				<div
					class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-blue-500/10 dark:bg-blue-500/5"
				>
					<Layers class="h-6 w-6 text-blue-500" />
				</div>
				<div class="flex flex-col">
					<CardTitle class="text-2xl font-bold text-foreground">Kubernetes Separation</CardTitle>
					<CardDescription class="text-base text-muted-foreground/80"
						>Namespace separation and cluster control limits.</CardDescription
					>
				</div>
			</CardHeader>
			<CardContent class="space-y-4 text-base leading-relaxed text-muted-foreground/90">
				<p>
					Security isolation is enforced at the cluster namespace boundary. Platform resources (the
					microservices grid, postgres, and minio) live in the <code>sh8t-el5msa</code> system space.
				</p>
				<p>
					Building tasks (spawned by Momiji via Kaniko builders) are executed in <code
						>platform-builds</code
					>. User applications and database resources are dynamically provisioned in
					<code>user-workloads</code>.
				</p>
				<div
					class="flex gap-3 rounded-lg border border-destructive/20 bg-destructive/10 p-4.5 text-[15px] leading-relaxed text-foreground/90 shadow-2xs"
				>
					<ShieldAlert class="mt-0.5 h-6 w-6 shrink-0 text-destructive" />
					<span>
						The <strong class="font-semibold text-foreground">Terminal service</strong> denylists namespaces
						explicitly in code, blocking any WebSocket attempts to attach exec targets in cluster control
						namespaces.
					</span>
				</div>
			</CardContent>
		</Card>
	</div>
</div>

<style>
	:global(.mermaid-container) {
		--client-stroke: #3b82f6;
		--client-fill: rgba(59, 130, 246, 0.06);
		--crud-stroke: #ef4444;
		--crud-fill: rgba(239, 68, 68, 0.06);
		--terminal-stroke: #f59e0b;
		--terminal-fill: rgba(245, 158, 11, 0.06);
		--k8s-stroke: #8b5cf6;
		--k8s-fill: rgba(139, 92, 246, 0.06);
		--pod-stroke: #0d9488;
		--pod-fill: rgba(13, 148, 136, 0.06);
		--momiji-stroke: #e11d48;
		--momiji-fill: rgba(225, 29, 72, 0.06);
		--github-stroke: #c084fc;
		--github-fill: rgba(192, 132, 252, 0.06);
		--auth-stroke: #059669;
		--auth-fill: rgba(5, 150, 105, 0.06);
		--iti-stroke: #0ea5e9;
		--iti-fill: rgba(14, 165, 233, 0.06);
	}
	:global(.dark .mermaid-container) {
		--client-stroke: #60a5fa;
		--client-fill: rgba(59, 130, 246, 0.15);
		--crud-stroke: #f87171;
		--crud-fill: rgba(239, 68, 68, 0.15);
		--terminal-stroke: #fbbf24;
		--terminal-fill: rgba(245, 158, 11, 0.15);
		--k8s-stroke: #a78bfa;
		--k8s-fill: rgba(139, 92, 246, 0.15);
		--pod-stroke: #2dd4bf;
		--pod-fill: rgba(13, 148, 136, 0.15);
		--momiji-stroke: #fb7185;
		--momiji-fill: rgba(225, 29, 72, 0.15);
		--github-stroke: #d8b4fe;
		--github-fill: rgba(192, 132, 252, 0.15);
		--auth-stroke: #34d399;
		--auth-fill: rgba(5, 150, 105, 0.15);
		--iti-stroke: #38bdf8;
		--iti-fill: rgba(14, 165, 233, 0.15);
	}

	/* CSS selector fallback styling for SVG rectangles (Sequence & Flowcharts) */
	:global(.mermaid-container [data-id='Dev'] rect) {
		fill: var(--client-fill) !important;
		stroke: var(--client-stroke) !important;
		stroke-width: 2px !important;
	}
	:global(.mermaid-container [data-id='FE'] rect) {
		fill: var(--client-fill) !important;
		stroke: var(--client-stroke) !important;
		stroke-width: 2px !important;
	}
	:global(.mermaid-container [data-id='CRUD'] rect) {
		fill: var(--crud-fill) !important;
		stroke: var(--crud-stroke) !important;
		stroke-width: 2px !important;
	}
	:global(.mermaid-container [data-id='TS'] rect) {
		fill: var(--terminal-fill) !important;
		stroke: var(--terminal-stroke) !important;
		stroke-width: 2px !important;
	}
	:global(.mermaid-container [data-id='K8s'] rect) {
		fill: var(--k8s-fill) !important;
		stroke: var(--k8s-stroke) !important;
		stroke-width: 2px !important;
	}
	:global(.mermaid-container [data-id='Momiji'] rect) {
		fill: var(--momiji-fill) !important;
		stroke: var(--momiji-stroke) !important;
		stroke-width: 2px !important;
	}
	:global(.mermaid-container [data-id='GH'] rect) {
		fill: var(--github-fill) !important;
		stroke: var(--github-stroke) !important;
		stroke-width: 2px !important;
	}
	:global(.mermaid-container [data-id='Auth'] rect) {
		fill: var(--auth-fill) !important;
		stroke: var(--auth-stroke) !important;
		stroke-width: 2px !important;
	}
	:global(.mermaid-container [data-id='ITI'] rect) {
		fill: var(--iti-fill) !important;
		stroke: var(--iti-stroke) !important;
		stroke-width: 2px !important;
	}

	/* Diagram Text Styling & Readability Overrides */
	:global(.mermaid-container svg text) {
		font-family: var(--font-sans) !important;
	}
	:global(.mermaid-container svg .node text, .mermaid-container svg .actor text) {
		font-size: 13px !important;
		font-weight: 600 !important;
		fill: var(--color-foreground) !important;
	}
	:global(.mermaid-container svg .edge-label text) {
		font-size: 11px !important;
		font-weight: 600 !important;
		fill: var(--color-foreground) !important;
	}
	:global(.mermaid-container svg .message text) {
		font-size: 11px !important;
		font-weight: 600 !important;
		fill: var(--color-foreground) !important;
	}
	:global(.mermaid-container svg .block text) {
		font-size: 11px !important;
		font-weight: 600 !important;
		fill: var(--color-foreground) !important;
	}
	:global(.mermaid-container svg .note text) {
		font-size: 11px !important;
		font-weight: 500 !important;
		fill: var(--color-foreground) !important;
	}
</style>
