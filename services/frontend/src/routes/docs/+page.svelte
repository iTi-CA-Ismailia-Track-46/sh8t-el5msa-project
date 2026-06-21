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
		Terminal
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
		}
	] as const;
</script>

<svelte:head>
	<title>Overview | Sh8t El5msa Platform Docs</title>
</svelte:head>

<div class="space-y-10">
	<!-- Hero Section -->
	<div class="space-y-4">
		<h1
			class="bg-linear-to-r from-foreground via-foreground to-foreground/80 bg-clip-text text-3xl font-extrabold tracking-tight text-transparent lg:text-4xl"
		>
			Platform Overview
		</h1>
		<p class="max-w-4xl text-xl leading-relaxed text-muted-foreground/90">
			Welcome to the technical specifications portal for <strong
				class="font-semibold text-foreground">Sh8t El5msa</strong
			>, a highly integrated, secure Kubernetes dev portal and container deployment engine.
		</p>
	</div>

	<!-- Main Overview Card -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<CardTitle class="flex items-center gap-3 text-2xl font-bold text-foreground">
				<BookOpen class="h-6 w-6 text-primary" />
				What is Sh8t El5msa?
			</CardTitle>
			<CardDescription class="text-base text-muted-foreground/85"
				>Understanding the platform mission and core technical capabilities.</CardDescription
			>
		</CardHeader>
		<CardContent
			class="space-y-5 text-base leading-relaxed text-muted-foreground/95 lg:text-[17px]"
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
	<div class="grid gap-6 sm:grid-cols-2">
		<Card class="border-border/40 bg-card shadow-xs">
			<CardHeader class="pb-2">
				<CardTitle class="flex items-center gap-2.5 text-lg font-bold text-foreground">
					<span class="text-xl">🛠️</span>
					<span>Self-Service Provisioning</span>
				</CardTitle>
			</CardHeader>
			<CardContent class="text-base leading-relaxed text-muted-foreground/90">
				Instantly register apps and databases (like PostgreSQL) inside designated namespaces without
				waiting for operations teams to provision clusters or set up DNS mappings.
			</CardContent>
		</Card>

		<Card class="border-border/40 bg-card shadow-xs">
			<CardHeader class="pb-2">
				<CardTitle class="flex items-center gap-2.5 text-lg font-bold text-foreground">
					<span class="text-xl">🔄</span>
					<span>Automated Git-Ops Pipelines</span>
				</CardTitle>
			</CardHeader>
			<CardContent class="text-base leading-relaxed text-muted-foreground/90">
				Continuous Deployment (CD) integrated out of the box. Any git-push commit triggers the Bun
				GitHub handler, which notifies CRUD to coordinate Kaniko build tasks in Rust.
			</CardContent>
		</Card>

		<Card class="border-border/40 bg-card shadow-xs">
			<CardHeader class="pb-2">
				<CardTitle class="flex items-center gap-2.5 text-lg font-bold text-foreground">
					<span class="text-xl">🖥️</span>
					<span>Web-based Live Shells</span>
				</CardTitle>
			</CardHeader>
			<CardContent class="text-base leading-relaxed text-muted-foreground/90">
				Inspect containers, debug processes, and view configurations inside live pods. The Bun-Hono
				WebSocket gateway pipes secure streams straight to xterm.js terminals in the dashboard.
			</CardContent>
		</Card>

		<Card class="border-border/40 bg-card shadow-xs">
			<CardHeader class="pb-2">
				<CardTitle class="flex items-center gap-2.5 text-lg font-bold text-foreground">
					<span class="text-xl">🔐</span>
					<span>End-to-End Cryptography</span>
				</CardTitle>
			</CardHeader>
			<CardContent class="text-base leading-relaxed text-muted-foreground/90">
				Secure configuration values and DB credentials using AES encryption inside PostgreSQL.
				Credentials are injected into the target pods in the cluster via K8s config map secrets.
			</CardContent>
		</Card>
	</div>

	<!-- Guide Navigation Links Grid -->
	<div class="space-y-6 pt-4">
		<h3 class="text-2xl font-bold tracking-tight text-foreground">Documentation Chapters</h3>
		<div class="grid gap-6 sm:grid-cols-2">
			{#each subSections as section (section.href)}
				{@const Icon = section.icon}
				<Card
					class="group border-border/40 bg-card shadow-xs transition-all duration-300 hover:border-primary/30 hover:shadow-sm"
				>
					<CardHeader class="flex flex-row items-center gap-4 pb-2">
						<div
							class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg {section.color} transition-all duration-300 group-hover:scale-105"
						>
							<Icon class="h-6 w-6" />
						</div>
						<div class="flex flex-col">
							<CardTitle
								class="text-lg font-bold text-foreground transition-colors group-hover:text-primary"
							>
								{section.title}
							</CardTitle>
						</div>
					</CardHeader>
					<CardContent class="space-y-4">
						<p class="text-base leading-relaxed text-muted-foreground/90">
							{section.description}
						</p>
						<Button
							variant="link"
							href={resolve(section.href)}
							class="h-auto gap-1 p-0 text-base font-semibold text-primary transition-colors hover:text-primary/80 hover:no-underline"
						>
							Read Chapter
							<ArrowRight class="h-4 w-4 transition-transform group-hover:translate-x-1" />
						</Button>
					</CardContent>
				</Card>
			{/each}
		</div>
	</div>
</div>
