<script lang="ts">
	import { renderMermaidSVG } from 'beautiful-mermaid';
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Key, GitBranch, Terminal } from 'lucide-svelte';

	const codeAuth = `
		sequenceDiagram
			participant FE as Frontend / Browser
			participant AS as Go Auth Service
			participant ITI as ITI Portal (.NET)

			FE->>AS: POST /api/v1/auth (Username/Password)
			AS->>ITI: GET /intlogin.aspx (Fetch verification tags)
			ITI-->>AS: Return HTML (Extract __VIEWSTATE, __EVENTVALIDATION)
			AS->>ITI: POST /intlogin.aspx (Submit form fields + credentials)

			alt Invalid Credentials
				ITI-->>AS: 200 OK with login form page (Failed redirect)
				AS-->>FE: 401 Unauthorized
			else Success Credentials
				ITI-->>AS: 302 Redirect to CourseEval.aspx
				AS->>AS: Generate JWT Tokens
				AS-->>FE: 200 OK (Access & Refresh tokens body)
			end
	`;

	const codeCD = `
		sequenceDiagram
			participant GH as GitHub Webhook
			participant GS as GitHub Service
			participant C as CRUD Service
			participant M as Momiji Engine
			participant K as Kubernetes API

			GH->>GS: POST /webhook/github (Push Event)
			GS->>GS: Verify Signature (x-hub-signature-256)
			GS->>C: POST /internal/apps/deploy (Repository + Commit Info)
			C->>M: POST /deploy (App Config)
			M-->>C: 200 OK (Returns Job Name, Status: Building)

			Note over M: Background Task Spawns (Tokio)
			M->>K: Create Kaniko Build Job Container
			loop Watcher
				M->>K: Inspect Job Status
				K-->>M: Still Executing...
			end
			K-->>M: Job Completed (Success)
			M->>C: PUT /status (Status: Deploying)
			M->>K: Patch Deployment, Service, HTTPRoute
			M->>C: PUT /status (Status: Running, URL attached)
	`;

	const codeTerminal = `
		graph TD
			FE[xterm.js Client / Frontend] -->|1. Request Terminal Token| CRUD[CRUD Service]
			CRUD -->|2. Issue Token| TS[Terminal Service]
			CRUD -.->|Returns single-use JWT Token| FE
			FE -->|3. WS Upgrade /terminal?token=...| TS
			TS -->|4. Resolve Target Pod| K8s[Kubernetes API]
			TS -->|5. Exec Attach TTY| K8s
			K8s -.-> Pod[Target Pod Container]
			TS ---|6. Pipe Stdin / Stdout TTY| Pod

			classDef client fill:var(--client-fill),stroke:var(--client-stroke),stroke-width:2px
			classDef crud fill:var(--crud-fill),stroke:var(--crud-stroke),stroke-width:2px
			classDef terminal fill:var(--terminal-fill),stroke:var(--terminal-stroke),stroke-width:2px
			classDef k8s fill:var(--k8s-fill),stroke:var(--k8s-stroke),stroke-width:2px
			classDef pod fill:var(--pod-fill),stroke:var(--pod-stroke),stroke-width:2px

			class FE client
			class CRUD crud
			class TS terminal
			class K8s k8s
			class Pod pod
	`;

	const renderOptions = $derived.by(() => {
		return {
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
		};
	});

	const svgAuth = $derived.by(() => {
		const rawSvg = renderMermaidSVG(codeAuth, renderOptions);
		return rawSvg
			.replace(/@import url\('[^']+'\);/g, '')
			.replace("font-family: 'Inter', system-ui, sans-serif;", 'font-family: var(--font-sans);');
	});
	const svgCD = $derived.by(() => {
		const rawSvg = renderMermaidSVG(codeCD, renderOptions);
		return rawSvg
			.replace(/@import url\('[^']+'\);/g, '')
			.replace("font-family: 'Inter', system-ui, sans-serif;", 'font-family: var(--font-sans);');
	});
	const svgTerminal = $derived.by(() => {
		const rawSvg = renderMermaidSVG(codeTerminal, renderOptions);
		return rawSvg
			.replace(/@import url\('[^']+'\);/g, '')
			.replace("font-family: 'Inter', system-ui, sans-serif;", 'font-family: var(--font-sans);');
	});
</script>

<svelte:head>
	<title>System Workflows | Sh8t El5msa Platform Docs</title>
</svelte:head>

<div class="space-y-10">
	<!-- Header -->
	<div class="space-y-4">
		<h1
			class="bg-linear-to-r from-foreground via-foreground to-foreground/80 bg-clip-text text-3xl font-extrabold tracking-tight text-transparent lg:text-4xl"
		>
			System Workflows
		</h1>
		<p class="max-w-4xl text-xl leading-relaxed text-muted-foreground/90">
			Detailed execution pathways showing how microservices align to complete authentication,
			deployment, and live socket console connections.
		</p>
	</div>

	<!-- 1. Scraper Auth -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-emerald-500/10 dark:bg-emerald-500/5"
			>
				<Key class="h-6 w-6 text-emerald-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>1. Scraping-based Student Authentication</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80"
					>Tracing cookie generation and security token extraction from the ASP.NET portal.</CardDescription
				>
			</div>
		</CardHeader>
		<CardContent class="space-y-6">
			<p class="text-base leading-relaxed text-muted-foreground/90 lg:text-[17px]">
				Because ITI portal system is a legacy .NET forms platform, our Go Auth service
				programmatically simulates the login flow. It first performs a GET request to scrape active
				verification keys before pushing user credentials.
			</p>
			<div
				class="mermaid-container flex justify-center overflow-x-auto rounded-lg border border-border/40 bg-muted/10 p-8 md:p-10"
			>
				<div class="flex min-w-200 justify-center py-8 text-center">
					<!-- eslint-disable-next-line svelte/no-at-html-tags -->
					{@html svgAuth}
				</div>
			</div>
		</CardContent>
	</Card>

	<!-- 2. CD Deployment -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-purple-500/10 dark:bg-purple-500/5"
			>
				<GitBranch class="h-6 w-6 text-purple-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>2. Continuous Git Deployment Pipeline</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80"
					>Automated container image build using Kaniko and resource rollout inside K8s.</CardDescription
				>
			</div>
		</CardHeader>
		<CardContent class="space-y-6">
			<p class="text-base leading-relaxed text-muted-foreground/90 lg:text-[17px]">
				When a push commit occurs on a connected repository, GitHub delivers a signed webhook
				payload to our Bun GitHub service. This trigger flows through Spring Boot CRUD to start the
				Tokio-managed compilations inside Momiji.
			</p>
			<div
				class="mermaid-container flex justify-center overflow-x-auto rounded-lg border border-border/40 bg-muted/10 p-8 md:p-10"
			>
				<div class="flex min-w-200 justify-center py-8 text-center">
					<!-- eslint-disable-next-line svelte/no-at-html-tags -->
					{@html svgCD}
				</div>
			</div>
		</CardContent>
	</Card>

	<!-- 3. Pod Terminal -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-blue-500/10 dark:bg-blue-500/5"
			>
				<Terminal class="h-6 w-6 text-blue-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>3. Pod Interactive Terminal Proxy</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80"
					>Piping container stream inputs and outputs using WebSocket gateway controls.</CardDescription
				>
			</div>
		</CardHeader>
		<CardContent class="space-y-6">
			<p class="text-base leading-relaxed text-muted-foreground/90 lg:text-[17px]">
				To support browser shells, the dashboard requests single-use WebSockets tokens from CRUD,
				which are verified by the Terminal Service. Upon upgrading the WebSocket, Terminal Service
				connects via K8s stream APIs, launching interactive TTY channels in the target pods.
			</p>
			<div
				class="mermaid-container flex justify-center overflow-x-auto rounded-lg border border-border/40 bg-muted/10 p-8 md:p-10"
			>
				<div class="flex min-w-200 justify-center py-8 text-center">
					<!-- eslint-disable-next-line svelte/no-at-html-tags -->
					{@html svgTerminal}
				</div>
			</div>
		</CardContent>
	</Card>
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
	:global(.mermaid-container [data-id='GS'] rect) {
		fill: var(--github-fill) !important;
		stroke: var(--github-stroke) !important;
		stroke-width: 2px !important;
	}
	:global(.mermaid-container [data-id='C'] rect) {
		fill: var(--crud-fill) !important;
		stroke: var(--crud-stroke) !important;
		stroke-width: 2px !important;
	}
	:global(.mermaid-container [data-id='M'] rect) {
		fill: var(--momiji-fill) !important;
		stroke: var(--momiji-stroke) !important;
		stroke-width: 2px !important;
	}
	:global(.mermaid-container [data-id='K'] rect) {
		fill: var(--k8s-fill) !important;
		stroke: var(--k8s-stroke) !important;
		stroke-width: 2px !important;
	}
	:global(.mermaid-container [data-id='Auth'] rect) {
		fill: var(--auth-fill) !important;
		stroke: var(--auth-stroke) !important;
		stroke-width: 2px !important;
	}
	:global(.mermaid-container [data-id='AS'] rect) {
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
