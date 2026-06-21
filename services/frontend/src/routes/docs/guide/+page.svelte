<script lang="ts">
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import {
		CheckCircle2,
		Terminal,
		ArrowRight,
		Info,
		FileText,
		PlayCircle,
		Globe,
		Box
	} from 'lucide-svelte';
</script>

<svelte:head>
	<title>User Guide | Sh8t El5msa Platform Docs</title>
</svelte:head>

<div class="space-y-10">
	<!-- Header -->
	<div class="space-y-4">
		<h1
			class="bg-gradient-to-r from-foreground via-foreground to-foreground/80 bg-clip-text text-3xl font-extrabold tracking-tight text-transparent lg:text-4xl"
		>
			User & Operations Guide
		</h1>
		<p class="max-w-4xl text-xl leading-relaxed text-muted-foreground/90">
			Complete walkthrough to register, build, and dynamically deploy your student apps and database
			instances inside the platform cluster.
		</p>
	</div>

	<!-- 1. General Deployment Concept -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<CardTitle class="flex items-center gap-3 text-2xl font-bold text-foreground">
				<Globe class="h-6 w-6 text-indigo-500" />
				Understanding Deployment Types
			</CardTitle>
			<CardDescription class="text-base font-medium text-muted-foreground/85">
				The platform matches your code target with the appropriate runtime container setup.
			</CardDescription>
		</CardHeader>
		<CardContent
			class="space-y-6 text-base leading-relaxed text-muted-foreground/90 lg:text-[17px]"
		>
			<p>Before onboard repositories, determine which application type fits your code workflow:</p>

			<div class="grid gap-6 pt-2 md:grid-cols-3">
				<!-- Server Option -->
				<div class="flex flex-col space-y-3 rounded-xl border border-border/40 bg-muted/5 p-5">
					<div class="flex items-center gap-2 font-bold text-foreground">
						<PlayCircle class="h-5 w-5 text-indigo-500" />
						Server App
					</div>
					<p class="text-[14.5px] leading-relaxed text-muted-foreground">
						For active backends (Spring Boot, Express, Axum, Python). Runs inside a dedicated pod,
						exposing a specific binding port. Needs a Dockerfile coordinates definition.
					</p>
				</div>

				<!-- Static Option -->
				<div class="flex flex-col space-y-3 rounded-xl border border-border/40 bg-muted/5 p-5">
					<div class="flex items-center gap-2 font-bold text-foreground">
						<Globe class="h-5 w-5 text-emerald-500" />
						Static Site
					</div>
					<p class="text-[14.5px] leading-relaxed text-muted-foreground">
						For frontends (Svelte, React, HTML). Spawns build containers executing custom commands
						(like <code>npm run build</code>), served automatically via global Nginx clusters.
					</p>
				</div>

				<!-- Docker Image Option -->
				<div class="flex flex-col space-y-3 rounded-xl border border-border/40 bg-muted/5 p-5">
					<div class="flex items-center gap-2 font-bold text-foreground">
						<Box class="h-5 w-5 text-purple-500" />
						Pre-built Image
					</div>
					<p class="text-[14.5px] leading-relaxed text-muted-foreground">
						Skip cluster build tasks by deploying compiled Docker images directly from registries
						like Docker Hub or GitHub CR. Ideal for off-the-shelf system apps.
					</p>
				</div>
			</div>
		</CardContent>
	</Card>

	<!-- 2. Step-by-Step Guide -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-indigo-500/10 dark:bg-indigo-500/5"
			>
				<CheckCircle2 class="h-6 w-6 text-indigo-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground">Onboarding Checklist</CardTitle>
				<CardDescription class="text-base text-muted-foreground/80"
					>From initial repository connection to active gateway URLs.</CardDescription
				>
			</div>
		</CardHeader>
		<CardContent
			class="space-y-6 text-base leading-relaxed text-muted-foreground/90 lg:text-[17px]"
		>
			<!-- Step 1 -->
			<div class="space-y-2.5">
				<div class="flex items-center gap-3 text-lg font-bold text-foreground">
					<span
						class="flex h-7 w-7 items-center justify-center rounded-full bg-primary/10 text-sm font-bold text-primary"
						>1</span
					>
					Authentication
				</div>
				<p class="pl-10">
					Sign in using your institutional Student Portal credentials. The Go Auth gateway queries
					the legacy portals to authenticate your credentials, returning standard, secure session
					tokens.
				</p>
			</div>

			<hr class="my-4 border-border/30" />

			<!-- Step 2 -->
			<div class="space-y-2.5">
				<div class="flex items-center gap-3 text-lg font-bold text-foreground">
					<span
						class="flex h-7 w-7 items-center justify-center rounded-full bg-primary/10 text-sm font-bold text-primary"
						>2</span
					>
					Configure Application Manifest
				</div>
				<p class="pl-10">
					Click <strong>New App</strong> on the dashboard console. In the onboarding form, populate the
					configurations matching your deployment type:
				</p>
				<div class="space-y-3 pt-2 pl-10">
					<div class="flex items-start gap-2 text-[15px] font-semibold text-foreground">
						<ArrowRight class="mt-1 h-4.5 w-4.5 shrink-0 text-primary" />
						<span
							><strong>Server configs:</strong> Provide the Git coordinates (Repository HTTPS URL
							and branch), target root directory, and the path to the Dockerfile (defaults to
							<code>./Dockerfile</code>). Specify the service Port matching your container's
							internal listener port.</span
						>
					</div>
					<div class="flex items-start gap-2 text-[15px] font-semibold text-foreground">
						<ArrowRight class="mt-1 h-4.5 w-4.5 shrink-0 text-primary" />
						<span
							><strong>Static configs:</strong> Define the Build Command (e.g.
							<code>npm run build</code>
							or <code>npm run generate</code>) and the Output Directory containing compiler assets
							(e.g. <code>dist</code>, <code>build</code>, or
							<code>.svelte-kit/output</code>).</span
						>
					</div>
					<div class="flex items-start gap-2 text-[15px] font-semibold text-foreground">
						<ArrowRight class="mt-1 h-4.5 w-4.5 shrink-0 text-primary" />
						<span
							><strong>Docker image configs:</strong> Provide the image reference string exactly
							(e.g. <code>postgres:16-alpine</code> or <code>nginx:latest</code>).</span
						>
					</div>
				</div>
			</div>

			<hr class="my-4 border-border/30" />

			<!-- Step 3 -->
			<div class="space-y-2.5">
				<div class="flex items-center gap-3 text-lg font-bold text-foreground">
					<span
						class="flex h-7 w-7 items-center justify-center rounded-full bg-primary/10 text-sm font-bold text-primary"
						>3</span
					>
					Configure Env Variables & App Secrets
				</div>
				<p class="pl-10">
					Add key-value coordinates under the <strong>Environment Variables</strong> accordion settings.
					These are encrypted immediately using AES key controls at-rest in the DB, and decrypted dynamically
					to mount as secure, cluster-internal environment mappings.
				</p>
			</div>

			<hr class="my-4 border-border/30" />

			<!-- Step 4 -->
			<div class="space-y-2.5">
				<div class="flex items-center gap-3 text-lg font-bold text-foreground">
					<span
						class="flex h-7 w-7 items-center justify-center rounded-full bg-primary/10 text-sm font-bold text-primary"
						>4</span
					>
					Dynamic Database Provisioning
				</div>
				<p class="pl-10">
					If your app requires relational storage, navigate to the <strong>Databases</strong>
					console and click <strong>New Database</strong>. Select PostgreSQL or MySQL, define your
					DB Name, Username, and Password, and link it to your target application. Momiji will
					provision a secure database instance on the fly and make connection endpoints accessible.
				</p>
			</div>
		</CardContent>
	</Card>

	<!-- 3. Monitoring Guide -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-emerald-500/10 dark:bg-emerald-500/5"
			>
				<Terminal class="h-6 w-6 text-emerald-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>Troubleshooting & Dashboard Tools</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80"
					>How to inspect compilation tasks and operate live terminal consoles.</CardDescription
				>
			</div>
		</CardHeader>
		<CardContent
			class="space-y-6 text-base leading-relaxed text-muted-foreground/90 lg:text-[17px]"
		>
			<div class="space-y-4">
				<h3 class="flex items-center gap-2 text-lg font-bold text-foreground">
					<FileText class="h-5 w-5 text-indigo-500" />
					1. Live Build Pipelines
				</h3>
				<p class="pl-7">
					When an application is created or updated via Git commits, a Tokio background worker is
					triggered inside Momiji, spawning a Kaniko build job. You can watch compilation logs in
					real-time on your dashboard <strong>Activity</strong> logs feed.
				</p>
			</div>

			<div class="space-y-4 pt-2">
				<h3 class="flex items-center gap-2 text-lg font-bold text-foreground">
					<Terminal class="h-5 w-5 text-primary" />
					2. Pod Terminal Gateway Console
				</h3>
				<p class="pl-7">
					Once status shows <code>RUNNING</code>, click the <strong>Terminal</strong> icon. The platform
					issues a short-lived ticket, upgrades the connection to WebSockets, and attaches an interactive
					`xterm.js` terminal shell right inside your browser. This enables you to inspect directories,
					check configurations, and run queries directly in your container pod workspace.
				</p>
				<div
					class="flex items-start gap-3 rounded-lg border border-border/40 bg-muted/20 p-4.5 pl-7 text-[14.5px]"
				>
					<Info class="mt-0.5 h-5 w-5 shrink-0 text-primary" />
					<span>
						<strong>Note:</strong> Sockets close automatically after 10 minutes of inactivity. Command
						input coordinates are validated to prevent illegal executions inside backend pods.
					</span>
				</div>
			</div>
		</CardContent>
	</Card>
</div>
