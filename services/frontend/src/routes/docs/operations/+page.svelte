<script lang="ts">
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Badge } from '$lib/components/ui/badge';
	import { AlertTriangle } from 'lucide-svelte';
</script>

<svelte:head>
	<title>Operations & SRE Runbooks | Sh8t El5msa Platform Docs</title>
</svelte:head>

<div class="space-y-8">
	<!-- Header -->
	<div class="space-y-2">
		<h1
			class="bg-linear-to-r from-foreground via-foreground to-foreground/80 bg-clip-text text-2xl font-bold tracking-tight text-transparent lg:text-3xl"
		>
			Operations & SRE Runbooks
		</h1>
		<p class="max-w-4xl text-base leading-relaxed text-muted-foreground/90">
			Incident response procedures, disaster recovery runbooks, and operational maintenance guides
			for the platform infrastructure and microservices grid.
		</p>
	</div>

	<!-- 1. Incident Response Matrix -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-1.5 pb-3">
			<div
				class="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-amber-500/10 dark:bg-amber-500/5"
			>
				<AlertTriangle class="h-5 w-5 text-amber-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-lg font-bold text-foreground"
					>Common Incident Response Matrix</CardTitle
				>
				<CardDescription class="text-sm text-muted-foreground/80">
					Quick triage and resolution workflows for active cluster alerts.
				</CardDescription>
			</div>
		</CardHeader>
		<CardContent class="space-y-6">
			<div class="overflow-x-auto">
				<table class="w-full text-left text-sm">
					<thead class="border-b border-border bg-muted/30 text-xs text-muted-foreground uppercase">
						<tr>
							<th class="px-4 py-3 font-semibold">Symptom / Alert</th>
							<th class="px-4 py-3 font-semibold">Probable Root Cause</th>
							<th class="px-4 py-3 font-semibold">Impacted Namespace</th>
							<th class="px-4 py-3 font-semibold">Action & Runbook</th>
						</tr>
					</thead>
					<tbody class="divide-y divide-border/40 font-mono text-[13.5px]">
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3.5 font-sans font-medium text-foreground"
								>Build Job OOMKilled / CrashLoop</td
							>
							<td class="px-4 py-3.5 font-sans text-muted-foreground"
								>Large artifact compilation or memory exhaustion</td
							>
							<td class="px-4 py-3.5"
								><Badge variant="outline" class="font-mono text-xs">build-pipeline</Badge></td
							>
							<td class="px-4 py-3.5 font-sans text-primary"
								><a href="#runbook-kaniko" class="hover:underline">SRE-01: Kaniko Scaling</a></td
							>
						</tr>
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3.5 font-sans font-medium text-foreground"
								>Gateway 503 Service Unavailable</td
							>
							<td class="px-4 py-3.5 font-sans text-muted-foreground"
								>App cold-start delay or readiness probe timeout</td
							>
							<td class="px-4 py-3.5"
								><Badge variant="outline" class="font-mono text-xs">envoy-gateway-system</Badge></td
							>
							<td class="px-4 py-3.5 font-sans text-primary"
								><a href="#runbook-gateway" class="hover:underline">SRE-02: Gateway Retries</a></td
							>
						</tr>
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3.5 font-sans font-medium text-foreground"
								>Postgres Connection Pool Exhaustion</td
							>
							<td class="px-4 py-3.5 font-sans text-muted-foreground"
								>Too many concurrent student database connections</td
							>
							<td class="px-4 py-3.5"
								><Badge variant="outline" class="font-mono text-xs">databases</Badge></td
							>
							<td class="px-4 py-3.5 font-sans text-primary"
								><a href="#runbook-databases" class="hover:underline">SRE-03: DB Recovery</a></td
							>
						</tr>
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3.5 font-sans font-medium text-foreground"
								>SealedSecret Decryption Failure</td
							>
							<td class="px-4 py-3.5 font-sans text-muted-foreground"
								>Missing or rotated private master key after cluster reinstall</td
							>
							<td class="px-4 py-3.5"
								><Badge variant="outline" class="font-mono text-xs">kube-system</Badge></td
							>
							<td class="px-4 py-3.5 font-sans text-primary"
								><a href="#runbook-secrets" class="hover:underline">SRE-04: Master Key Restore</a
								></td
							>
						</tr>
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3.5 font-sans font-medium text-foreground"
								>Zot Registry Disk Full</td
							>
							<td class="px-4 py-3.5 font-sans text-muted-foreground"
								>Unpruned ephemeral image layers from historical builds</td
							>
							<td class="px-4 py-3.5"
								><Badge variant="outline" class="font-mono text-xs">registry</Badge></td
							>
							<td class="px-4 py-3.5 font-sans text-primary"
								><a href="#runbook-zot" class="hover:underline">SRE-05: Layer GC</a></td
							>
						</tr>
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3.5 font-sans font-medium text-foreground"
								>Terminal Disconnect (Codes 4401/4403/4429)</td
							>
							<td class="px-4 py-3.5 font-sans text-muted-foreground"
								>Expired JWT, denylisted namespace, or session limit reached</td
							>
							<td class="px-4 py-3.5"
								><Badge variant="outline" class="font-mono text-xs">sh8t-el5msa</Badge></td
							>
							<td class="px-4 py-3.5 font-sans text-primary"
								><a href="#runbook-terminal" class="hover:underline">SRE-06: TTY Triage</a></td
							>
						</tr>
					</tbody>
				</table>
			</div>
		</CardContent>
	</Card>

	<!-- 2. Detailed Runbooks -->
	<div class="space-y-8">
		<!-- Runbook 1: Kaniko -->
		<Card id="runbook-kaniko" class="border-border/40 bg-card shadow-xs">
			<CardHeader class="space-y-2">
				<div class="flex items-center gap-2">
					<Badge class="bg-indigo-500/10 text-indigo-500 dark:bg-indigo-500/20"
						>Runbook SRE-01</Badge
					>
					<span class="text-xs font-semibold text-muted-foreground uppercase"
						>Kaniko Build Pipeline</span
					>
				</div>
				<CardTitle class="text-xl font-bold text-foreground"
					>Handling Kaniko Build Failures & Resource Exhaustion</CardTitle
				>
			</CardHeader>
			<CardContent class="space-y-4 text-base leading-relaxed text-muted-foreground/90">
				<p>
					Kaniko build pods run in the <code>build-pipeline</code> namespace. When a job fails with
					<code>OOMKilled</code> or exit code 137, inspect recent logs in Loki or query the cluster:
				</p>
				<div
					class="rounded-lg border border-border/40 bg-muted/20 p-4 font-mono text-xs text-foreground"
				>
					# Check status of recent build jobs<br />
					kubectl get jobs -n build-pipeline --sort-by=.metadata.creationTimestamp<br /><br />
					# Inspect Kaniko executor logs<br />
					kubectl logs -n build-pipeline job/kaniko-build-&lt;build-id&gt; -c kaniko<br /><br />
					# Clean stuck or dead build jobs<br />
					kubectl delete job -n build-pipeline --field-selector status.successful=0
				</div>
			</CardContent>
		</Card>

		<!-- Runbook 2: Gateway Retries -->
		<Card id="runbook-gateway" class="border-border/40 bg-card shadow-xs">
			<CardHeader class="space-y-2">
				<div class="flex items-center gap-2">
					<Badge class="bg-emerald-500/10 text-emerald-500 dark:bg-emerald-500/20"
						>Runbook SRE-02</Badge
					>
					<span class="text-xs font-semibold text-muted-foreground uppercase"
						>Envoy Ingress Gateway</span
					>
				</div>
				<CardTitle class="text-xl font-bold text-foreground"
					>Cold-Start Mitigation & 503 Gateway Troubleshooting</CardTitle
				>
			</CardHeader>
			<CardContent class="space-y-4 text-base leading-relaxed text-muted-foreground/90">
				<p>
					The platform implements an automated <code>BackendTrafficPolicy</code> on Envoy Gateway to handle
					container spin-up delays. If clients experience HTTP 503 errors during cold starts:
				</p>
				<ul class="list-disc space-y-2 pl-6">
					<li>
						Verify that the target pod in the <code>apps</code> namespace is passing its
						liveness/readiness probes:
						<code class="text-xs">kubectl get pods -n apps -l app=&lt;app-name&gt;</code>
					</li>
					<li>
						Verify the <code>BackendTrafficPolicy</code> exponential backoff settings in
						<code>infra/k8s/gateway/traffic-policy.yml</code> (default: 5 retries with 2s interval).
					</li>
					<li>
						Verify the Envoy Proxy logs: <code class="text-xs"
							>kubectl logs -n envoy-gateway-system -l app.kubernetes.io/name=envoy</code
						>
					</li>
				</ul>
			</CardContent>
		</Card>

		<!-- Runbook 3: Databases -->
		<Card id="runbook-databases" class="border-border/40 bg-card shadow-xs">
			<CardHeader class="space-y-2">
				<div class="flex items-center gap-2">
					<Badge class="bg-purple-500/10 text-purple-500 dark:bg-purple-500/20"
						>Runbook SRE-03</Badge
					>
					<span class="text-xs font-semibold text-muted-foreground uppercase"
						>Database Persistence</span
					>
				</div>
				<CardTitle class="text-xl font-bold text-foreground"
					>Database StatefulSet Recovery & Manual Snapshots</CardTitle
				>
			</CardHeader>
			<CardContent class="space-y-4 text-base leading-relaxed text-muted-foreground/90">
				<p>
					User databases run inside the <code>databases</code> namespace as stateful instances. To perform
					manual backups or recover from data corruption:
				</p>
				<div
					class="rounded-lg border border-border/40 bg-muted/20 p-4 font-mono text-xs text-foreground"
				>
					# Export a full PostgreSQL backup<br />
					kubectl exec -n databases postgres-0 -- pg_dumpall -U postgres &gt; backup-$(date +%F).sql<br
					/><br />
					# Restore PostgreSQL backup<br />
					cat backup.sql | kubectl exec -i -n databases postgres-0 -- psql -U postgres<br /><br />
					# Check database disk storage volume utilization<br />
					kubectl exec -n databases postgres-0 -- df -h /var/lib/postgresql/data
				</div>
			</CardContent>
		</Card>

		<!-- Runbook 4: Sealed Secrets -->
		<Card id="runbook-secrets" class="border-border/40 bg-card shadow-xs">
			<CardHeader class="space-y-2">
				<div class="flex items-center gap-2">
					<Badge class="bg-blue-500/10 text-blue-500 dark:bg-blue-500/20">Runbook SRE-04</Badge>
					<span class="text-xs font-semibold text-muted-foreground uppercase"
						>Secrets Management</span
					>
				</div>
				<CardTitle class="text-xl font-bold text-foreground"
					>SealedSecrets Master Key Backup & Recovery</CardTitle
				>
			</CardHeader>
			<CardContent class="space-y-4 text-base leading-relaxed text-muted-foreground/90">
				<p>
					If the cluster is re-installed, all <code>SealedSecret</code> manifests require the original
					private key to decrypt successfully:
				</p>
				<div
					class="rounded-lg border border-border/40 bg-muted/20 p-4 font-mono text-xs text-foreground"
				>
					# Backup current SealedSecrets master decryption key<br />
					kubectl get secret -n kube-system -l sealedsecrets.bitnami.com/sealed-secret-key -o yaml &gt;
					master-key.yaml<br /><br />
					# Restore master key to a new cluster<br />
					kubectl apply -f master-key.yaml<br />
					kubectl rollout restart deployment/sealed-secrets-controller -n kube-system
				</div>
			</CardContent>
		</Card>

		<!-- Runbook 5: Zot Registry -->
		<Card id="runbook-zot" class="border-border/40 bg-card shadow-xs">
			<CardHeader class="space-y-2">
				<div class="flex items-center gap-2">
					<Badge class="bg-amber-500/10 text-amber-500 dark:bg-amber-500/20">Runbook SRE-05</Badge>
					<span class="text-xs font-semibold text-muted-foreground uppercase">OCI Registry</span>
				</div>
				<CardTitle class="text-xl font-bold text-foreground"
					>Zot Container Registry Storage & Layer Garbage Collection</CardTitle
				>
			</CardHeader>
			<CardContent class="space-y-4 text-base leading-relaxed text-muted-foreground/90">
				<p>
					The internal Zot registry in the <code>registry</code> namespace stores compiled Kaniko application
					images. To inspect disk usage and prune orphan layers:
				</p>
				<div
					class="rounded-lg border border-border/40 bg-muted/20 p-4 font-mono text-xs text-foreground"
				>
					# Check Zot persistent volume utilization<br />
					kubectl exec -n registry deployment/zot -- df -h /var/lib/zot<br /><br />
					# List image repositories stored in local Zot registry<br />
					curl -s http://zot.registry.svc.cluster.local:5000/v2/_catalog<br /><br />
					# Trigger Zot pod restart to reload garbage collection cycles<br />
					kubectl rollout restart deployment/zot -n registry
				</div>
			</CardContent>
		</Card>

		<!-- Runbook 6: Terminal Gateway -->
		<Card id="runbook-terminal" class="border-border/40 bg-card shadow-xs">
			<CardHeader class="space-y-2">
				<div class="flex items-center gap-2">
					<Badge class="bg-teal-500/10 text-teal-500 dark:bg-teal-500/20">Runbook SRE-06</Badge>
					<span class="text-xs font-semibold text-muted-foreground uppercase"
						>WebSocket Gateway</span
					>
				</div>
				<CardTitle class="text-xl font-bold text-foreground"
					>Terminal WebSocket Disconnection & Code Triage</CardTitle
				>
			</CardHeader>
			<CardContent class="space-y-4 text-base leading-relaxed text-muted-foreground/90">
				<p>
					When browser xterm.js sessions disconnect abruptly, examine the custom WebSocket close
					code:
				</p>
				<ul class="list-disc space-y-2 pl-6">
					<li>
						<strong>Code 4401 (Unauthorized):</strong> The session JWT expired or its unique
						<code>jti</code> claim was already consumed. Re-request a terminal session token from the
						dashboard.
					</li>
					<li>
						<strong>Code 4403 (Forbidden):</strong> The user attempted to attach to a protected
						namespace (e.g. <code>sh8t-el5msa</code>, <code>kube-system</code>). Terminal access is
						strictly permitted only in <code>apps</code>.
					</li>
					<li>
						<strong>Code 4429 (Too Many Requests):</strong> The user exceeded the 2 concurrent session
						limit. Terminate an existing active terminal tab before opening a new one.
					</li>
				</ul>
			</CardContent>
		</Card>
	</div>
</div>
