<script lang="ts">
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Badge } from '$lib/components/ui/badge';
	import { ShieldCheck, Lock, Cpu, Layers, Terminal, Network } from 'lucide-svelte';
</script>

<svelte:head>
	<title>Security & Sandboxing | Sh8t El5msa Platform Docs</title>
</svelte:head>

<div class="space-y-8">
	<!-- Header -->
	<div class="space-y-2">
		<h1
			class="bg-linear-to-r from-foreground via-foreground to-foreground/80 bg-clip-text text-2xl font-bold tracking-tight text-transparent lg:text-3xl"
		>
			Security & Sandboxing Architecture
		</h1>
		<p class="max-w-4xl text-base leading-relaxed text-muted-foreground/90">
			Technical breakdown of container isolation, virtualization boundaries, network policies, and
			cryptographic secret management across the platform.
		</p>
	</div>

	<!-- 1. Multi-Layer Sandboxing Overview -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-1.5 pb-3">
			<div
				class="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-emerald-500/10 dark:bg-emerald-500/5"
			>
				<ShieldCheck class="h-5 w-5 text-emerald-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-lg font-bold text-foreground"
					>Defense-in-Depth Isolation Model</CardTitle
				>
				<CardDescription class="text-sm text-muted-foreground/80">
					How the platform protects host infrastructure and isolates student/user workloads.
				</CardDescription>
			</div>
		</CardHeader>
		<CardContent class="space-y-6">
			<div class="grid gap-6 md:grid-cols-3">
				<!-- Layer 1 -->
				<div class="space-y-3 rounded-xl border border-border/40 bg-muted/10 p-5">
					<div class="flex items-center gap-2 font-bold text-foreground">
						<Cpu class="h-5 w-5 text-indigo-500" />
						gVisor (runsc) Kernel
					</div>
					<p class="text-sm leading-relaxed text-muted-foreground">
						User pods run under Google's <strong>gVisor (runsc)</strong> OCI runtime. Rather than sharing
						the host Linux kernel directly, gVisor intercepts syscalls in user space, preventing container
						breakout exploits.
					</p>
				</div>

				<!-- Layer 2 -->
				<div class="space-y-3 rounded-xl border border-border/40 bg-muted/10 p-5">
					<div class="flex items-center gap-2 font-bold text-foreground">
						<Network class="h-5 w-5 text-emerald-500" />
						Default-Deny Network
					</div>
					<p class="text-sm leading-relaxed text-muted-foreground">
						Kubernetes <code>NetworkPolicy</code> rules in the <code>apps</code> namespace block all
						cross-namespace traffic to internal control planes, allowing only inbound traffic from
						the Envoy Ingress Gateway and outbound to the <code>databases</code> namespace.
					</p>
				</div>

				<!-- Layer 3 -->
				<div class="space-y-3 rounded-xl border border-border/40 bg-muted/10 p-5">
					<div class="flex items-center gap-2 font-bold text-foreground">
						<Layers class="h-5 w-5 text-purple-500" />
						Resource Quotas
					</div>
					<p class="text-sm leading-relaxed text-muted-foreground">
						Strict <code>ResourceQuota</code> and <code>LimitRange</code> constraints prevent noisy neighbors
						and DoS attacks by capping total namespace CPU (1.5 cores), memory (6Gi), and ephemeral disk
						space.
					</p>
				</div>
			</div>
		</CardContent>
	</Card>

	<!-- 2. Terminal Security -->
	<Card class="border-border/40 bg-card shadow-xs">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-orange-500/10 dark:bg-orange-500/5"
			>
				<Terminal class="h-6 w-6 text-orange-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>Interactive Terminal Gateway Security</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80">
					Guarantees that web-based shell executions cannot compromise system boundaries.
				</CardDescription>
			</div>
		</CardHeader>
		<CardContent class="space-y-5 text-base leading-relaxed text-muted-foreground/90">
			<ul class="list-disc space-y-3 pl-6">
				<li>
					<strong>Single-Use JWT Tokens:</strong> Every terminal request receives a short-lived (5
					min) JWT containing a unique <code>jti</code> claim. The token is immediately invalidated upon
					connection to prevent replay attacks.
				</li>
				<li>
					<strong>Strict Namespace Denylist:</strong> The terminal gateway denylists critical
					namespaces:
					<div class="mt-2 flex flex-wrap gap-2">
						<Badge variant="destructive">kube-system</Badge>
						<Badge variant="destructive">observability</Badge>
						<Badge variant="destructive">cert-manager</Badge>
						<Badge variant="destructive">storage</Badge>
						<Badge variant="destructive">registry</Badge>
						<Badge variant="destructive">sh8t-el5msa</Badge>
					</div>
				</li>
				<li>
					<strong>Session Limits & Inactivity Timeouts:</strong> Users are restricted to a maximum of
					2 concurrent terminal sessions. Sessions idle for more than 10 minutes are terminated automatically.
				</li>
			</ul>
		</CardContent>
	</Card>

	<!-- 3. Secrets & Cryptography -->
	<Card class="border-border/40 bg-card shadow-xs">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-blue-500/10 dark:bg-blue-500/5"
			>
				<Lock class="h-6 w-6 text-blue-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>Secrets Lifecycle & Encryption at Rest</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80">
					End-to-end handling of environment variables, database passwords, and private tokens.
				</CardDescription>
			</div>
		</CardHeader>
		<CardContent class="space-y-4 text-base leading-relaxed text-muted-foreground/90">
			<div class="space-y-4">
				<div class="rounded-lg border border-border/40 bg-muted/15 p-4.5">
					<h4 class="font-bold text-foreground">1. Database-Level Encryption (AES-256 GCM)</h4>
					<p class="mt-1 text-sm text-muted-foreground">
						Sensitive environment variables marked with <code>isSecret=true</code> are encrypted in PostgreSQL
						using a 32-character AES symmetric key. Plaintext secrets are never stored in database tables.
					</p>
				</div>
				<div class="rounded-lg border border-border/40 bg-muted/15 p-4.5">
					<h4 class="font-bold text-foreground">2. Ephemeral Pod Injection</h4>
					<p class="mt-1 text-sm text-muted-foreground">
						During deployment, Momiji injects secrets into the user application pod as native
						Kubernetes <code>Secret</code> environment bindings. Secrets are never embedded inside built
						container image layers.
					</p>
				</div>
				<div class="rounded-lg border border-border/40 bg-muted/15 p-4.5">
					<h4 class="font-bold text-foreground">3. Redaction in Logs & Snapshots</h4>
					<p class="mt-1 text-sm text-muted-foreground">
						Deployment historical snapshots in CRUD strictly strip secret environment variables
						before persisting snapshot JSONs to prevent accidental credential leakage in UI
						deployment histories.
					</p>
				</div>
			</div>
		</CardContent>
	</Card>
</div>
