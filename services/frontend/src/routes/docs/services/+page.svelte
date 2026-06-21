<script lang="ts">
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Label } from '$lib/components/ui/label';
	import { Server, Cpu, Terminal, GitBranch, Key } from 'lucide-svelte';
</script>

<svelte:head>
	<title>Services Specs | Sh8t El5msa Platform Docs</title>
</svelte:head>

<div class="space-y-10">
	<!-- Header -->
	<div class="space-y-4">
		<h1
			class="bg-gradient-to-r from-foreground via-foreground to-foreground/80 bg-clip-text text-3xl font-extrabold tracking-tight text-transparent lg:text-4xl"
		>
			Services Specifications
		</h1>
		<p class="max-w-4xl text-xl leading-relaxed text-muted-foreground/90">
			Deep-dive details of microservices configurations, environmental requirements, and API route
			definitions.
		</p>
	</div>

	<!-- 1. CRUD Specs -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-orange-500/10 dark:bg-orange-500/5"
			>
				<Server class="h-6 w-6 text-orange-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>com.sh8tel5msa.crud (Spring Boot)</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80"
					>Core Java application orchestrating platform configurations and databases.</CardDescription
				>
			</div>
		</CardHeader>
		<CardContent
			class="space-y-6 text-base leading-relaxed text-muted-foreground/90 lg:text-[17px]"
		>
			<p>
				Communicates with PostgreSQL to store app manifests, environment configurations, and
				deployment history. Incorporates custom Spring Security interceptor filters to validate
				bearer tokens against the Go Auth service before allowing dashboard changes. Encrypts
				environment variable values at rest using AES cryptography before storage.
			</p>

			<!-- Properties Table -->
			<div class="space-y-4 pt-2">
				<Label class="text-base font-bold text-foreground"
					>Important Properties (application.properties):</Label
				>
				<div class="overflow-x-auto rounded-lg border border-border/40 bg-card">
					<table class="w-full border-collapse text-left text-[15px]">
						<thead>
							<tr class="border-b border-border/40 bg-muted/50">
								<th class="p-3.5 font-semibold text-foreground">Property Key</th>
								<th class="p-3.5 font-semibold text-foreground">Purpose</th>
								<th class="p-3.5 font-semibold text-foreground">Default Value</th>
							</tr>
						</thead>
						<tbody class="divide-y divide-border/30">
							<tr>
								<td class="p-3.5 font-mono text-[14px] font-semibold text-foreground"
									>spring.datasource.url</td
								>
								<td class="p-3.5">JDBC connection path for PostgreSQL database.</td>
								<td class="p-3.5 font-mono text-[13px] text-muted-foreground"
									>jdbc:postgresql://localhost:5432/demo</td
								>
							</tr>
							<tr>
								<td class="p-3.5 font-mono text-[14px] font-semibold text-foreground"
									>auth.service.server-url</td
								>
								<td class="p-3.5">Endpoint URL used to verify dashboard JWT logins.</td>
								<td class="p-3.5 font-mono text-[13px] text-muted-foreground"
									>http://localhost:8000/api/v1</td
								>
							</tr>
							<tr>
								<td class="p-3.5 font-mono text-[14px] font-semibold text-foreground"
									>momiji.service.server-url</td
								>
								<td class="p-3.5">Rust-Axum build executor webhook endpoint.</td>
								<td class="p-3.5 font-mono text-[13px] text-muted-foreground"
									>http://localhost:6969</td
								>
							</tr>
							<tr>
								<td class="p-3.5 font-mono text-[14px] font-semibold text-foreground"
									>terminal.service.server-url</td
								>
								<td class="p-3.5">Gateway host used to structure browser WebSockets.</td>
								<td class="p-3.5 font-mono text-[13px] text-muted-foreground">localhost:3002</td>
							</tr>
							<tr>
								<td class="p-3.5 font-mono text-[14px] font-semibold text-foreground"
									>encryption.key</td
								>
								<td class="p-3.5">32-character key for encrypting app secrets.</td>
								<td class="p-3.5 font-mono text-[13px] text-muted-foreground"
									>&lt;32-char-key&gt;</td
								>
							</tr>
						</tbody>
					</table>
				</div>
			</div>
		</CardContent>
	</Card>

	<!-- 2. Momiji Specs -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-red-500/10 dark:bg-red-500/5"
			>
				<Cpu class="h-6 w-6 text-red-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground">Momiji (Rust Axum Engine)</CardTitle>
				<CardDescription class="text-base text-muted-foreground/80"
					>Tokio-powered container compilation and K8s orchestration backend.</CardDescription
				>
			</div>
		</CardHeader>
		<CardContent
			class="space-y-6 text-base leading-relaxed text-muted-foreground/90 lg:text-[17px]"
		>
			<p>
				Operates downstream from the Spring Boot API. When requested, it executes building jobs
				using Kaniko, pushes images to the internal docker registry, manages PostgreSQL and MySQL
				database provisioning, and watch-rolls out deployments in user-workloads namespaces.
			</p>

			<!-- Config Table -->
			<div class="space-y-4 pt-2">
				<Label class="text-base font-bold text-foreground"
					>Required Environment Configurations:</Label
				>
				<div class="overflow-x-auto rounded-lg border border-border/40 bg-card">
					<table class="w-full border-collapse text-left text-[15px]">
						<thead>
							<tr class="border-b border-border/40 bg-muted/50">
								<th class="p-3.5 font-semibold text-foreground">Environment Key</th>
								<th class="p-3.5 font-semibold text-foreground">Purpose</th>
								<th class="p-3.5 font-semibold text-foreground">Example Value</th>
							</tr>
						</thead>
						<tbody class="divide-y divide-border/30">
							<tr>
								<td class="p-3.5 font-mono text-[14px] font-semibold text-foreground"
									>BUILD_NAMESPACE</td
								>
								<td class="p-3.5">K8s namespace where Kaniko compilation jobs execute.</td>
								<td class="p-3.5 font-mono text-[13px] text-muted-foreground">platform-builds</td>
							</tr>
							<tr>
								<td class="p-3.5 font-mono text-[14px] font-semibold text-foreground"
									>APPS_NAMESPACE</td
								>
								<td class="p-3.5">Kubernetes namespace containing active user pods.</td>
								<td class="p-3.5 font-mono text-[13px] text-muted-foreground">user-workloads</td>
							</tr>
							<tr>
								<td class="p-3.5 font-mono text-[14px] font-semibold text-foreground"
									>REGISTRY_URL</td
								>
								<td class="p-3.5">Internal container registry used to store app images.</td>
								<td class="p-3.5 font-mono text-[13px] text-muted-foreground"
									>registry.default.svc.cluster.local:5000</td
								>
							</tr>
							<tr>
								<td class="p-3.5 font-mono text-[14px] font-semibold text-foreground"
									>ELASTISERVICE_PROM_URL</td
								>
								<td class="p-3.5">Prometheus cluster URL for query custom autoscaling.</td>
								<td class="p-3.5 font-mono text-[13px] text-muted-foreground"
									>http://prometheus:9090</td
								>
							</tr>
						</tbody>
					</table>
				</div>
			</div>
		</CardContent>
	</Card>

	<!-- 3. Terminal Specs -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-blue-500/10 dark:bg-blue-500/5"
			>
				<Terminal class="h-6 w-6 text-blue-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>Terminal Service (TS Bun Hono)</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80"
					>Secure container shell WebSocket gateway piping exec streams.</CardDescription
				>
			</div>
		</CardHeader>
		<CardContent
			class="space-y-6 text-base leading-relaxed text-muted-foreground/90 lg:text-[17px]"
		>
			<p>
				Pipes standard input/output directly to target pods using Kubernetes stream endpoints.
				Supports interactive terminals with resizing support, utilizing Hono and <code
					>@hono/node-ws</code
				> on port 3002.
			</p>

			<!-- Config Table -->
			<div class="space-y-4 pt-2">
				<Label class="text-base font-bold text-foreground">Environment configurations:</Label>
				<div class="overflow-x-auto rounded-lg border border-border/40 bg-card">
					<table class="w-full border-collapse text-left text-[15px]">
						<thead>
							<tr class="border-b border-border/40 bg-muted/50">
								<th class="p-3.5 font-semibold text-foreground">Environment Key</th>
								<th class="p-3.5 font-semibold text-foreground">Purpose</th>
								<th class="p-3.5 font-semibold text-foreground">Example Value</th>
							</tr>
						</thead>
						<tbody class="divide-y divide-border/30">
							<tr>
								<td class="p-3.5 font-mono text-[14px] font-semibold text-foreground"
									>TERMINAL_SECRET</td
								>
								<td class="p-3.5">Secret string used to verify session JWT tokens.</td>
								<td class="p-3.5 font-mono text-[13px] text-muted-foreground"
									>SuperSecretTerminalKey</td
								>
							</tr>
							<tr>
								<td class="p-3.5 font-mono text-[14px] font-semibold text-foreground"
									>INACTIVITY_LIMIT_MS</td
								>
								<td class="p-3.5">Timeout interval after which inactive connections close.</td>
								<td class="p-3.5 font-mono text-[13px] text-muted-foreground"
									>600000 (10 minutes)</td
								>
							</tr>
							<tr>
								<td class="p-3.5 font-mono text-[14px] font-semibold text-foreground"
									>PING_INTERVAL_MS</td
								>
								<td class="p-3.5">WebSocket keep-alive ping interval.</td>
								<td class="p-3.5 font-mono text-[13px] text-muted-foreground">20000 (20 seconds)</td
								>
							</tr>
						</tbody>
					</table>
				</div>
			</div>
		</CardContent>
	</Card>

	<!-- 4. GitHub Specs -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-purple-500/10 dark:bg-purple-500/5"
			>
				<GitBranch class="h-6 w-6 text-purple-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>GitHub Service (TS Bun Hono)</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80"
					>OAuth repository listing, token scoping, and webhook verification agent.</CardDescription
				>
			</div>
		</CardHeader>
		<CardContent
			class="space-y-6 text-base leading-relaxed text-muted-foreground/90 lg:text-[17px]"
		>
			<p>
				Handles GitHub integration and OAuth workflows. Authenticates Git client access, verifies
				installation IDs, issues short-lived repository clone credentials for Kaniko tasks, and
				parses commit logs from GitHub Push events to coordinate automated continuous deployment
				triggers.
			</p>
		</CardContent>
	</Card>

	<!-- 5. Auth Specs -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-emerald-500/10 dark:bg-emerald-500/5"
			>
				<Key class="h-6 w-6 text-emerald-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground">Auth Service (Go / Chi)</CardTitle>
				<CardDescription class="text-base text-muted-foreground/80"
					>ASP.NET credentials verification and JWT token provider.</CardDescription
				>
			</div>
		</CardHeader>
		<CardContent
			class="space-y-6 text-base leading-relaxed text-muted-foreground/90 lg:text-[17px]"
		>
			<p>
				Submits username and password credentials to the institutional student portal, scraping
				verification parameters (like <code>__VIEWSTATE</code> and <code>__EVENTVALIDATION</code>)
				to log the user in securely. On successful verification, it issues short-lived JWT tokens
				(expiring in 15 minutes) to the client.
			</p>
		</CardContent>
	</Card>
</div>
