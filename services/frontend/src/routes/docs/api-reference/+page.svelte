<script lang="ts">
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Badge } from '$lib/components/ui/badge';
	import { Button } from '$lib/components/ui/button';
	import { FileCode, ExternalLink, AlertCircle, Layers } from 'lucide-svelte';
</script>

<svelte:head>
	<title>API Reference & Contracts | Sh8t El5msa Platform Docs</title>
</svelte:head>

<div class="space-y-8">
	<!-- Header -->
	<div class="space-y-2">
		<h1
			class="bg-linear-to-r from-foreground via-foreground to-foreground/80 bg-clip-text text-2xl font-bold tracking-tight text-transparent lg:text-3xl"
		>
			API Reference & Contracts
		</h1>
		<p class="max-w-4xl text-base leading-relaxed text-muted-foreground/90">
			Machine-readable specifications, interactive Scalar/Swagger UI documentation links, and
			standardized error taxonomies across all platform microservices.
		</p>
	</div>

	<!-- 1. Interactive Docs Catalog -->
	<div class="grid gap-6 md:grid-cols-3">
		<!-- CRUD API -->
		<Card class="border-border/40 bg-card shadow-xs">
			<CardHeader class="pb-3">
				<div class="flex items-center justify-between">
					<Badge class="bg-indigo-500/10 text-indigo-500">Core Orchestrator</Badge>
					<span class="font-mono text-xs text-muted-foreground">:8080</span>
				</div>
				<CardTitle class="text-xl font-bold text-foreground">CRUD Service API</CardTitle>
				<CardDescription class="text-sm text-muted-foreground">
					Spring Boot control plane for apps, databases, deployments, and logs.
				</CardDescription>
			</CardHeader>
			<CardContent class="space-y-3">
				<p class="text-xs text-muted-foreground">OpenAPI 3.0 via SpringDoc & Scalar UI.</p>
				<div class="flex flex-col gap-2 pt-2">
					<Button
						variant="outline"
						size="sm"
						href="http://localhost:8080/docs"
						target="_blank"
						class="w-full justify-between text-xs"
					>
						<span>Scalar Interactive UI</span>
						<ExternalLink class="h-3.5 w-3.5" />
					</Button>
					<Button
						variant="ghost"
						size="sm"
						href="http://localhost:8080/api/v1/api-docs"
						target="_blank"
						class="w-full justify-between text-xs text-muted-foreground"
					>
						<span>OpenAPI JSON Spec</span>
						<FileCode class="h-3.5 w-3.5" />
					</Button>
				</div>
			</CardContent>
		</Card>

		<!-- Momiji API -->
		<Card class="border-border/40 bg-card shadow-xs">
			<CardHeader class="pb-3">
				<div class="flex items-center justify-between">
					<Badge class="bg-rose-500/10 text-rose-500">Execution Engine</Badge>
					<span class="font-mono text-xs text-muted-foreground">:8080</span>
				</div>
				<CardTitle class="text-xl font-bold text-foreground">Momiji Engine API</CardTitle>
				<CardDescription class="text-sm text-muted-foreground">
					Rust/Axum engine for Kaniko builds, K8s reconciliation, and DB DDL.
				</CardDescription>
			</CardHeader>
			<CardContent class="space-y-3">
				<p class="text-xs text-muted-foreground">OpenAPI 3.0 via Utoipa & Scalar UI.</p>
				<div class="flex flex-col gap-2 pt-2">
					<Button
						variant="outline"
						size="sm"
						href="http://localhost:6969/docs"
						target="_blank"
						class="w-full justify-between text-xs"
					>
						<span>Scalar Interactive UI</span>
						<ExternalLink class="h-3.5 w-3.5" />
					</Button>
					<Button
						variant="ghost"
						size="sm"
						href="http://localhost:6969/api-docs"
						target="_blank"
						class="w-full justify-between text-xs text-muted-foreground"
					>
						<span>OpenAPI JSON Spec</span>
						<FileCode class="h-3.5 w-3.5" />
					</Button>
				</div>
			</CardContent>
		</Card>

		<!-- GitHub Webhook API -->
		<Card class="border-border/40 bg-card shadow-xs">
			<CardHeader class="pb-3">
				<div class="flex items-center justify-between">
					<Badge class="bg-purple-500/10 text-purple-500">GitHub Ingress</Badge>
					<span class="font-mono text-xs text-muted-foreground">:3001</span>
				</div>
				<CardTitle class="text-xl font-bold text-foreground">GitHub Ingress API</CardTitle>
				<CardDescription class="text-sm text-muted-foreground">
					Bun/Hono handler for webhooks, repo access, and token generation.
				</CardDescription>
			</CardHeader>
			<CardContent class="space-y-3">
				<p class="text-xs text-muted-foreground">OpenAPI 3.0 via @hono/zod-openapi.</p>
				<div class="flex flex-col gap-2 pt-2">
					<Button
						variant="outline"
						size="sm"
						href="http://localhost:3001/docs"
						target="_blank"
						class="w-full justify-between text-xs"
					>
						<span>Scalar Interactive UI</span>
						<ExternalLink class="h-3.5 w-3.5" />
					</Button>
					<Button
						variant="ghost"
						size="sm"
						href="http://localhost:3001/openapi.json"
						target="_blank"
						class="w-full justify-between text-xs text-muted-foreground"
					>
						<span>OpenAPI JSON Spec</span>
						<FileCode class="h-3.5 w-3.5" />
					</Button>
				</div>
			</CardContent>
		</Card>
	</div>

	<!-- 2. Standardized Error Response Taxonomy -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-amber-500/10 dark:bg-amber-500/5"
			>
				<AlertCircle class="h-6 w-6 text-amber-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>Standardized Error Response Taxonomy</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80">
					Uniform JSON error schema implemented across all platform microservices.
				</CardDescription>
			</div>
		</CardHeader>
		<CardContent class="space-y-6">
			<p class="text-sm text-muted-foreground">
				All microservices adhere to RFC 7807 problem details specifications, returning structured
				error payloads:
			</p>
			<div
				class="rounded-lg border border-border/40 bg-muted/20 p-4 font-mono text-xs text-foreground"
			>
				&#123;<br />
				&nbsp;&nbsp;"timestamp": "2026-08-20T13:30:00Z",<br />
				&nbsp;&nbsp;"status": 404,<br />
				&nbsp;&nbsp;"error": "ResourceNotFoundException",<br />
				&nbsp;&nbsp;"message": "App with ID 42 was not found",<br />
				&nbsp;&nbsp;"correlationId": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",<br />
				&nbsp;&nbsp;"path": "/api/v1/apps/42"<br />
				&#125;
			</div>

			<div class="overflow-x-auto">
				<table class="w-full text-left text-sm">
					<thead class="border-b border-border bg-muted/30 text-xs text-muted-foreground uppercase">
						<tr>
							<th class="px-4 py-3 font-semibold">HTTP Status</th>
							<th class="px-4 py-3 font-semibold">Error Classification</th>
							<th class="px-4 py-3 font-semibold">Typical Scenario</th>
						</tr>
					</thead>
					<tbody class="divide-y divide-border/40 font-mono text-[13.5px]">
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3"><Badge variant="outline">400 Bad Request</Badge></td>
							<td class="px-4 py-3 font-sans font-medium text-foreground">Validation Failure</td>
							<td class="px-4 py-3 font-sans text-muted-foreground"
								>Malformed body, invalid branch name, missing repoUrl</td
							>
						</tr>
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3"><Badge variant="destructive">401 Unauthorized</Badge></td>
							<td class="px-4 py-3 font-sans font-medium text-foreground">Authentication Missing</td
							>
							<td class="px-4 py-3 font-sans text-muted-foreground"
								>Missing or expired JWT Access token in Authorization header</td
							>
						</tr>
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3"><Badge variant="destructive">403 Forbidden</Badge></td>
							<td class="px-4 py-3 font-sans font-medium text-foreground">Access Denied</td>
							<td class="px-4 py-3 font-sans text-muted-foreground"
								>User does not own the app, or target namespace is denylisted in TTY</td
							>
						</tr>
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3"><Badge variant="outline">404 Not Found</Badge></td>
							<td class="px-4 py-3 font-sans font-medium text-foreground">Entity Not Found</td>
							<td class="px-4 py-3 font-sans text-muted-foreground"
								>App ID, Deployment ID, or Database instance does not exist</td
							>
						</tr>
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3"><Badge variant="outline">409 Conflict</Badge></td>
							<td class="px-4 py-3 font-sans font-medium text-foreground">State Conflict</td>
							<td class="px-4 py-3 font-sans text-muted-foreground"
								>App name or database alias is already in use by another resource</td
							>
						</tr>
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3"><Badge variant="destructive">500 Server Error</Badge></td>
							<td class="px-4 py-3 font-sans font-medium text-foreground">Internal Exception</td>
							<td class="px-4 py-3 font-sans text-muted-foreground"
								>Kubernetes API connection refused, MinIO S3 error</td
							>
						</tr>
					</tbody>
				</table>
			</div>
		</CardContent>
	</Card>

	<!-- 3. Headers & Tracing -->
	<Card class="border-border/40 bg-card shadow-xs">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-blue-500/10 dark:bg-blue-500/5"
			>
				<Layers class="h-6 w-6 text-blue-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>Standard Request Headers & Tracing</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80">
					Headers required for authentication, tenancy, and distributed tracing.
				</CardDescription>
			</div>
		</CardHeader>
		<CardContent class="space-y-4 text-base leading-relaxed text-muted-foreground/90">
			<ul class="list-disc space-y-3 pl-6">
				<li>
					<strong><code>Authorization: Bearer &lt;JWT&gt;</code></strong>: Required for all
					authenticated endpoints. Minted by the Go Auth service upon login.
				</li>
				<li>
					<strong><code>x-correlation-id: &lt;UUID&gt;</code></strong>: Propagated across all
					microservice hops (SvelteKit ➔ CRUD ➔ Momiji ➔ K8s logs) for distributed debugging.
				</li>
			</ul>
		</CardContent>
	</Card>
</div>
