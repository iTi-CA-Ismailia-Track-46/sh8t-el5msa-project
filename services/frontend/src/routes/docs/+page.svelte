<script lang="ts">
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Button } from '$lib/components/ui/button';
	import { resolve } from '$app/paths';
	import {
		Layers,
		Cpu,
		Workflow,
		CheckCircle2,
		BookOpen,
		ArrowRight,
		Terminal,
		Wrench,
		ShieldCheck,
		FileCode,
		Lock,
		Boxes,
		Server
	} from 'lucide-svelte';

	const subSections = [
		{
			title: 'System Architecture',
			description:
				'Explore the architectural flow chart and overall topology of our microservices.',
			href: '/docs/architecture',
			icon: Layers,
			color: 'text-indigo-500 bg-indigo-500/10 dark:bg-indigo-500/5'
		},
		{
			title: 'Services Specs',
			description:
				'In-depth configurations, dependencies, endpoints, and variables for all microservices.',
			href: '/docs/services',
			icon: Cpu,
			color: 'text-purple-500 bg-purple-500/10 dark:bg-purple-500/5'
		},
		{
			title: 'Infrastructure & Topology',
			description:
				'Envoy Gateway API, Zot OCI Registry, RustFS S3, and Alloy/Loki observability stack.',
			href: '/docs/infrastructure',
			icon: Server,
			color: 'text-cyan-500 bg-cyan-500/10 dark:bg-cyan-500/5'
		},
		{
			title: 'System Workflows',
			description:
				'Trace interactions across the system during auth, deployments, and terminal executions.',
			href: '/docs/workflows',
			icon: Workflow,
			color: 'text-emerald-500 bg-emerald-500/10 dark:bg-emerald-500/5'
		},
		{
			title: 'User Guide',
			description:
				'Complete walkthrough to register, build, and dynamically deploy your student apps and databases.',
			href: '/docs/guide',
			icon: CheckCircle2,
			color: 'text-blue-500 bg-blue-500/10 dark:bg-blue-500/5'
		},
		{
			title: 'Developer Guide',
			description:
				'Technical guide for code owners detailing microservices setups, token routing, and secure shell tickets.',
			href: '/docs/dev-guide',
			icon: Terminal,
			color: 'text-orange-500 bg-orange-500/10 dark:bg-orange-500/5'
		},
		{
			title: 'Operations & SRE',
			description:
				'Incident runbooks, troubleshooting 503s/OOMs, database recovery, and cluster maintenance.',
			href: '/docs/operations',
			icon: Wrench,
			color: 'text-amber-500 bg-amber-500/10 dark:bg-amber-500/5'
		},
		{
			title: 'Security & Sandboxing',
			description:
				'gVisor (runsc) virtualization, network policy isolation, and AES-256 GCM secrets management.',
			href: '/docs/security',
			icon: ShieldCheck,
			color: 'text-teal-500 bg-teal-500/10 dark:bg-teal-500/5'
		},
		{
			title: 'API Reference',
			description:
				'Interactive Scalar & OpenAPI specifications, error taxonomy, and cross-service headers.',
			href: '/docs/api-reference',
			icon: FileCode,
			color: 'text-sky-500 bg-sky-500/10 dark:bg-sky-500/5'
		}
	] as const;
</script>

<svelte:head>
	<title>Overview | Sh8t El5msa Platform Docs</title>
</svelte:head>

<div class="space-y-8">
	<!-- Hero Section -->
	<div class="space-y-2">
		<h1
			class="bg-linear-to-r from-foreground via-foreground to-foreground/80 bg-clip-text text-2xl font-bold tracking-tight text-transparent lg:text-3xl"
		>
			Platform Overview
		</h1>
		<p class="max-w-4xl text-base leading-relaxed text-muted-foreground/90">
			Welcome to the technical specifications portal for <strong
				class="font-semibold text-foreground">Sh8t El5msa</strong
			>, a highly integrated, secure Kubernetes dev portal and container deployment engine.
		</p>
	</div>

	<!-- Main Overview Card -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-1.5 pb-3">
			<CardTitle class="flex items-center gap-2.5 text-lg font-bold text-foreground">
				<BookOpen class="h-5 w-5 text-primary" />
				What is Sh8t El5msa?
			</CardTitle>
			<CardDescription class="text-sm text-muted-foreground/85"
				>Understanding the platform mission and core technical capabilities.</CardDescription
			>
		</CardHeader>
		<CardContent
			class="space-y-3 text-sm leading-relaxed text-muted-foreground/90"
		>
			<p>
				Sh8t El5msa is a developer-centric internal container orchestration portal designed to
				streamline Kubernetes workflows. It bridges the gap between raw git codebases and running
				deployments, providing developers with a web dashboard to manage their software life cycles.
			</p>
			<p>
				Rather than writing complex YAML manifests, configuring build actions, or manually setting
				up DB storage volumes, developers specify their GitHub configurations, database instances,
				and key variables directly within the UI. The platform manages the heavy lifting: checking
				repo permissions, compiling source code to docker images using Kaniko, building ingress
				routes, and launching secure live terminals.
			</p>
		</CardContent>
	</Card>

	<!-- Key Platform Capabilities -->
	<div class="grid gap-4 sm:grid-cols-2">
		<Card class="border-border/40 bg-card shadow-xs">
			<CardHeader class="pb-2">
				<CardTitle class="flex items-center gap-2 text-sm font-bold text-foreground">
					<Boxes class="h-4 w-4 text-indigo-500" />
					<span>Self-Service Provisioning</span>
				</CardTitle>
			</CardHeader>
			<CardContent class="text-xs leading-relaxed text-muted-foreground/90">
				Instantly register apps and databases (like PostgreSQL) inside designated namespaces without
				waiting for operations teams to provision clusters or set up DNS mappings.
			</CardContent>
		</Card>

		<Card class="border-border/40 bg-card shadow-xs">
			<CardHeader class="pb-2">
				<CardTitle class="flex items-center gap-2 text-sm font-bold text-foreground">
					<Workflow class="h-4 w-4 text-emerald-500" />
					<span>Automated Git-Ops Pipelines</span>
				</CardTitle>
			</CardHeader>
			<CardContent class="text-xs leading-relaxed text-muted-foreground/90">
				Continuous Deployment (CD) integrated out of the box. Any git-push commit triggers the Bun
				GitHub handler, which notifies CRUD to coordinate Kaniko build tasks in Rust.
			</CardContent>
		</Card>

		<Card class="border-border/40 bg-card shadow-xs">
			<CardHeader class="pb-2">
				<CardTitle class="flex items-center gap-2 text-sm font-bold text-foreground">
					<Terminal class="h-4 w-4 text-orange-500" />
					<span>Web-based Live Shells</span>
				</CardTitle>
			</CardHeader>
			<CardContent class="text-xs leading-relaxed text-muted-foreground/90">
				Inspect containers, debug processes, and view configurations inside live pods. The Bun-Hono
				WebSocket gateway pipes secure streams straight to xterm.js terminals in the dashboard.
			</CardContent>
		</Card>

		<Card class="border-border/40 bg-card shadow-xs">
			<CardHeader class="pb-2">
				<CardTitle class="flex items-center gap-2 text-sm font-bold text-foreground">
					<Lock class="h-4 w-4 text-purple-500" />
					<span>End-to-End Cryptography</span>
				</CardTitle>
			</CardHeader>
			<CardContent class="text-xs leading-relaxed text-muted-foreground/90">
				Secure configuration values and DB credentials using AES encryption inside PostgreSQL.
				Credentials are injected into the target pods in the cluster via K8s config map secrets.
			</CardContent>
		</Card>
	</div>

	<!-- Guide Navigation Links Grid -->
	<div class="space-y-4 pt-2">
		<h3 class="text-lg font-bold tracking-tight text-foreground">Documentation Chapters</h3>
		<div class="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
			{#each subSections as section (section.href)}
				{@const Icon = section.icon}
				<Card
					class="group border-border/40 bg-card shadow-xs transition-all duration-300 hover:border-primary/30 hover:shadow-sm"
				>
					<CardHeader class="flex flex-row items-center gap-3 pb-1.5">
						<div
							class="flex h-9 w-9 shrink-0 items-center justify-center rounded-md {section.color} transition-all duration-300 group-hover:scale-105"
						>
							<Icon class="h-4 w-4" />
						</div>
						<div class="flex flex-col">
							<CardTitle
								class="text-sm font-bold text-foreground transition-colors group-hover:text-primary"
							>
								{section.title}
							</CardTitle>
						</div>
					</CardHeader>
					<CardContent class="space-y-3">
						<p class="text-xs leading-relaxed text-muted-foreground/90">
							{section.description}
						</p>
						<Button
							variant="link"
							href={resolve(section.href)}
							class="h-auto gap-1 p-0 text-xs font-semibold text-primary transition-colors hover:text-primary/80 hover:no-underline"
						>
							Read Chapter
							<ArrowRight class="h-3.5 w-3.5 transition-transform group-hover:translate-x-1" />
						</Button>
					</CardContent>
				</Card>
			{/each}
		</div>
	</div>
</div>
