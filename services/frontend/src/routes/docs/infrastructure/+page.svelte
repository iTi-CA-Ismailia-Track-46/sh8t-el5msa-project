<script lang="ts">
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Badge } from '$lib/components/ui/badge';
	import {
		Server,
		Network,
		HardDrive,
		Activity,
		Boxes,
		ShieldCheck,
		Radio,
		Eye,
		RefreshCw,
		Layers,
		CheckCircle2,
		Terminal,
		Lock,
		Cpu
	} from 'lucide-svelte';
</script>

<svelte:head>
	<title>Infrastructure & Cluster Topology | Sh8t El5msa Platform Docs</title>
</svelte:head>

<div class="space-y-8">
	<!-- Header -->
	<div class="space-y-2">
		<h1
			class="bg-linear-to-r from-foreground via-foreground to-foreground/80 bg-clip-text text-2xl font-bold tracking-tight text-transparent lg:text-3xl"
		>
			Infrastructure & Cluster Topology
		</h1>
		<p class="max-w-4xl text-base leading-relaxed text-muted-foreground/90">
			Comprehensive architectural specifications for the Kubernetes foundational infrastructure,
			Envoy Gateway ingress routing, OCI storage engines, and the unified Grafana Alloy
			observability pipeline.
		</p>
	</div>

	<!-- 1. High-Level Ingress & Routing -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-1.5 pb-3">
			<div
				class="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-indigo-500/10 dark:bg-indigo-500/5"
			>
				<Network class="h-6 w-6 text-indigo-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>Cluster Ingress & Gateway API Routing</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80">
					How external HTTP and HTTPS traffic reaches user workloads and platform microservices.
				</CardDescription>
			</div>
		</CardHeader>
		<CardContent class="space-y-6 text-base leading-relaxed text-muted-foreground/90">
			<p>
				The platform adopts the modern <strong>Kubernetes Gateway API</strong> (<code
					>gateway.networking.k8s.io/v1</code
				>) implemented via <strong>Envoy Gateway</strong>. Ingress traffic is exposed via NodePorts
				on host ports <code>30080</code> (HTTP) and <code>30443</code> (HTTPS).
			</p>

			<div class="grid gap-6 md:grid-cols-2">
				<div class="space-y-3 rounded-xl border border-border/40 bg-muted/10 p-5">
					<div class="flex items-center gap-2 font-bold text-foreground">
						<Radio class="h-5 w-5 text-indigo-500" />
						Wildcard Routing & TLS
					</div>
					<p class="text-sm leading-relaxed text-muted-foreground">
						The Gateway listens on <code>*.sh8t-el5msa.opik.net</code>. Automatic HTTP-to-HTTPS
						redirection (HTTP 301) is enforced by a dedicated HTTPRoute. TLS certificates are
						provisioned and rotated by <strong>Cert-Manager</strong> using the <code>iti-ca</code> issuer.
					</p>
				</div>

				<div class="space-y-3 rounded-xl border border-border/40 bg-muted/10 p-5">
					<div class="flex items-center gap-2 font-bold text-foreground">
						<RefreshCw class="h-5 w-5 text-emerald-500" />
						Cold-Start Traffic Policy
					</div>
					<p class="text-sm leading-relaxed text-muted-foreground">
						To support scale-to-zero workloads, Envoy Gateway enforces a <code
							>BackendTrafficPolicy</code
						> with automated retry logic (5 retries with exponential backoff up to 2 seconds) on connection
						stream refusals while sleeping pods wake up.
					</p>
				</div>
			</div>

			<div
				class="rounded-lg border border-border/40 bg-muted/20 p-4 font-mono text-xs text-foreground"
			>
				# Sample Generated HTTPRoute Manifest<br />
				apiVersion: gateway.networking.k8s.io/v1<br />
				kind: HTTPRoute<br />
				metadata:<br />
				&nbsp;&nbsp;name: my-app-route<br />
				&nbsp;&nbsp;namespace: apps<br />
				spec:<br />
				&nbsp;&nbsp;parentRefs:<br />
				&nbsp;&nbsp;&nbsp;&nbsp;- name: apps-gateway<br />
				&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;namespace: envoy-gateway-system<br />
				&nbsp;&nbsp;hostnames:<br />
				&nbsp;&nbsp;&nbsp;&nbsp;- "my-app.sh8t-el5msa.opik.net"<br />
				&nbsp;&nbsp;rules:<br />
				&nbsp;&nbsp;&nbsp;&nbsp;- matches:<br />
				&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;- path: &#123; type: PathPrefix, value: / &#125;<br
				/>
				&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;backendRefs:<br />
				&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;- name: my-app-service<br />
				&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;port: 80
			</div>
		</CardContent>
	</Card>

	<!-- 2. Storage & Registry Grid -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-purple-500/10 dark:bg-purple-500/5"
			>
				<HardDrive class="h-6 w-6 text-purple-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>Container Storage & OCI Registry Subsystems</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80">
					Persistent volumes, internal Docker image storage, and S3-compatible asset management.
				</CardDescription>
			</div>
		</CardHeader>
		<CardContent class="space-y-6 text-base leading-relaxed text-muted-foreground/90">
			<div class="grid gap-6 md:grid-cols-3">
				<!-- Zot -->
				<div class="space-y-3 rounded-xl border border-border/40 bg-muted/10 p-5">
					<div class="flex items-center gap-2 font-bold text-foreground">
						<Boxes class="h-5 w-5 text-indigo-500" />
						Zot OCI Registry
					</div>
					<p class="text-sm leading-relaxed text-muted-foreground">
						Runs in namespace <code>registry</code> at
						<code>zot.registry.svc.cluster.local:5000</code>. Provides low-latency image push/pull
						operations for Kaniko builders with image deduplication and local disk storage at
						<code>/var/lib/zot</code>.
					</p>
				</div>

				<!-- RustFS / MinIO -->
				<div class="space-y-3 rounded-xl border border-border/40 bg-muted/10 p-5">
					<div class="flex items-center gap-2 font-bold text-foreground">
						<Server class="h-5 w-5 text-purple-500" />
						RustFS / MinIO S3
					</div>
					<p class="text-sm leading-relaxed text-muted-foreground">
						Runs in namespace <code>storage</code>. Serves static frontend distribution assets to
						Nginx proxies and stores chunked index tables for Grafana Loki without external cloud
						dependencies.
					</p>
				</div>

				<!-- Local Path -->
				<div class="space-y-3 rounded-xl border border-border/40 bg-muted/10 p-5">
					<div class="flex items-center gap-2 font-bold text-foreground">
						<HardDrive class="h-5 w-5 text-emerald-500" />
						Local-Path CSI Storage
					</div>
					<p class="text-sm leading-relaxed text-muted-foreground">
						Provides dynamic PersistentVolumeClaim (PVC) provisioning for PostgreSQL and MySQL
						StatefulSets in the <code>databases</code> namespace and CRUD PostgreSQL stateful instances.
					</p>
				</div>
			</div>
		</CardContent>
	</Card>

	<!-- 3. Observability Architecture -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-sky-500/10 dark:bg-sky-500/5"
			>
				<Activity class="h-6 w-6 text-sky-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>Unified Observability Architecture (Alloy + Loki + VictoriaMetrics)</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80">
					High-throughput log processing pipelines, structured JSON parsing, and PromQL metrics
					backend.
				</CardDescription>
			</div>
		</CardHeader>
		<CardContent class="space-y-6 text-base leading-relaxed text-muted-foreground/90">
			<p>
				Observability runs as a unified telemetry pipeline configured in <code
					>infra/k8s/o11y-alloy/config.yml</code
				>:
			</p>

			<div class="grid gap-6 md:grid-cols-2">
				<!-- Alloy Logging Pipeline -->
				<div class="space-y-3 rounded-xl border border-border/40 bg-muted/10 p-5">
					<span class="font-bold text-foreground">1. Log Processing Engine (Alloy ➔ Loki)</span>
					<ul class="list-disc space-y-1.5 pl-5 text-sm text-muted-foreground">
						<li>
							<strong>Streams:</strong> Harvests container logs from <code>sh8t-el5msa</code>,
							<code>apps</code>, and <code>build-pipeline</code> namespaces.
						</li>
						<li>
							<strong>Processing Stages:</strong> Executes <code>stage.cri</code>, structured JSON
							extraction (<code>level</code>, <code>msg</code>, <code>timestamp</code>,
							<code>duration</code>), and regex level detection.
						</li>
						<li>
							<strong>Normalization:</strong> Strips Windows carriage returns (<code>\r</code>) and
							normalizes internal registry hostnames.
						</li>
						<li>
							<strong>Output:</strong> Flushes batches to Loki (<code>:3100</code>) with a 200ms
							batch buffer.
						</li>
					</ul>
				</div>

				<!-- Alloy Metrics Pipeline -->
				<div class="space-y-3 rounded-xl border border-border/40 bg-muted/10 p-5">
					<span class="font-bold text-foreground"
						>2. Metrics Ingestion Engine (Alloy ➔ VictoriaMetrics)</span
					>
					<ul class="list-disc space-y-1.5 pl-5 text-sm text-muted-foreground">
						<li>
							<strong>Hardware Exporters:</strong> Scrapes Node Exporter CPU/RAM/Disk metrics every 30s.
						</li>
						<li>
							<strong>Container cAdvisor:</strong> Scrapes Kubelet cAdvisor (<code
								>:443/proxy/metrics/cadvisor</code
							>) for per-pod resource utilization.
						</li>
						<li>
							<strong>Envoy Telemetry:</strong> Scrapes Envoy Gateway Control Plane (<code
								>:19001/metrics</code
							>) and Proxy Data Plane (<code>:19001/stats/prometheus</code>).
						</li>
						<li>
							<strong>Output:</strong> Ships via Prometheus Remote Write to VictoriaMetrics (<code
								>:8428</code
							>).
						</li>
					</ul>
				</div>
			</div>
		</CardContent>
	</Card>

	<!-- 4. Dynamic Controllers & Sandboxing -->
	<Card class="border-border/40 bg-card shadow-xs">
		<CardHeader class="space-y-2">
			<div
				class="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-amber-500/10 dark:bg-amber-500/5"
			>
				<Boxes class="h-6 w-6 text-amber-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-2xl font-bold text-foreground"
					>Platform Operators & Security Controllers</CardTitle
				>
				<CardDescription class="text-base text-muted-foreground/80">
					Autonomous Kubernetes controllers maintaining cluster state, security boundaries, and live
					reloading.
				</CardDescription>
			</div>
		</CardHeader>
		<CardContent class="space-y-4 text-base leading-relaxed text-muted-foreground/90">
			<div class="grid gap-6 md:grid-cols-4">
				<div class="space-y-2 rounded-xl border border-border/40 bg-muted/10 p-4.5">
					<Badge class="bg-indigo-500/10 text-indigo-500">Autoscaling</Badge>
					<h4 class="font-bold text-foreground">Kube-Elasti</h4>
					<p class="text-xs leading-relaxed text-muted-foreground">
						TrueFoundry autoscaler in namespace <code>elasti</code> scaling idle user apps to zero and
						spinning them up on active HTTP requests.
					</p>
				</div>

				<div class="space-y-2 rounded-xl border border-border/40 bg-muted/10 p-4.5">
					<Badge class="bg-emerald-500/10 text-emerald-500">Live Reload</Badge>
					<h4 class="font-bold text-foreground">Stakater Reloader</h4>
					<p class="text-xs leading-relaxed text-muted-foreground">
						Watches ConfigMaps and Secrets, triggering zero-downtime rolling restarts on deployments
						when configuration values change.
					</p>
				</div>

				<div class="space-y-2 rounded-xl border border-border/40 bg-muted/10 p-4.5">
					<Badge class="bg-purple-500/10 text-purple-500">Encryption</Badge>
					<h4 class="font-bold text-foreground">SealedSecrets</h4>
					<p class="text-xs leading-relaxed text-muted-foreground">
						Bitnami controller in <code>kube-system</code> providing asymmetric decryption of encrypted
						secret manifests committed to Git.
					</p>
				</div>

				<div class="space-y-2 rounded-xl border border-border/40 bg-muted/10 p-4.5">
					<Badge class="bg-rose-500/10 text-rose-500">Sandbox</Badge>
					<h4 class="font-bold text-foreground">gVisor (runsc)</h4>
					<p class="text-xs leading-relaxed text-muted-foreground">
						Kernel virtualization RuntimeClass intercepting Linux syscalls in user space to isolate
						user apps from host nodes.
					</p>
				</div>
			</div>
		</CardContent>
	</Card>

	<!-- 5. Component Manifest Reference Map -->
	<Card class="border-border/40 bg-card shadow-xs">
		<CardHeader class="space-y-2">
			<CardTitle class="text-2xl font-bold text-foreground"
				>Infrastructure Manifest & Namespace Directory Map</CardTitle
			>
			<CardDescription class="text-base text-muted-foreground/80">
				Directory structure and target Kubernetes namespaces across all infrastructure components.
			</CardDescription>
		</CardHeader>
		<CardContent>
			<div class="overflow-x-auto">
				<table class="w-full text-left text-sm">
					<thead class="border-b border-border bg-muted/30 text-xs text-muted-foreground uppercase">
						<tr>
							<th class="px-4 py-3 font-semibold">Component Directory</th>
							<th class="px-4 py-3 font-semibold">Target Namespace</th>
							<th class="px-4 py-3 font-semibold">Primary Resources</th>
							<th class="px-4 py-3 font-semibold">Setup Command</th>
						</tr>
					</thead>
					<tbody class="divide-y divide-border/40 font-mono text-[13.5px]">
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3 font-sans font-medium text-foreground">infra/k8s/gateway</td>
							<td class="px-4 py-3"><Badge variant="outline">envoy-gateway-system</Badge></td>
							<td class="px-4 py-3 font-sans text-muted-foreground"
								>GatewayClass, Gateway, HTTPRoute, TrafficPolicy</td
							>
							<td class="px-4 py-3 text-xs text-primary">./setup.sh</td>
						</tr>
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3 font-sans font-medium text-foreground">infra/k8s/cert-manager</td
							>
							<td class="px-4 py-3"><Badge variant="outline">cert-manager</Badge></td>
							<td class="px-4 py-3 font-sans text-muted-foreground"
								>ClusterIssuer, Certificates, CA Secrets</td
							>
							<td class="px-4 py-3 text-xs text-primary">./setup_baremetal.sh</td>
						</tr>
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3 font-sans font-medium text-foreground">infra/k8s/zot</td>
							<td class="px-4 py-3"><Badge variant="outline">registry</Badge></td>
							<td class="px-4 py-3 font-sans text-muted-foreground"
								>Zot Deployment, PersistentVolumeClaim, Service</td
							>
							<td class="px-4 py-3 text-xs text-primary">kubectl apply -f .</td>
						</tr>
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3 font-sans font-medium text-foreground">infra/k8s/rustfs</td>
							<td class="px-4 py-3"><Badge variant="outline">storage</Badge></td>
							<td class="px-4 py-3 font-sans text-muted-foreground"
								>MinIO / RustFS S3 Deployment, Buckets</td
							>
							<td class="px-4 py-3 text-xs text-primary">kubectl apply -f .</td>
						</tr>
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3 font-sans font-medium text-foreground">infra/k8s/databases</td>
							<td class="px-4 py-3"><Badge variant="outline">databases</Badge></td>
							<td class="px-4 py-3 font-sans text-muted-foreground"
								>PostgreSQL & MySQL StatefulSets, PVCs</td
							>
							<td class="px-4 py-3 text-xs text-primary">./setup.sh</td>
						</tr>
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3 font-sans font-medium text-foreground">infra/k8s/o11y-alloy</td>
							<td class="px-4 py-3"><Badge variant="outline">observability</Badge></td>
							<td class="px-4 py-3 font-sans text-muted-foreground"
								>Alloy DaemonSet, Pipeline ConfigMap, RBAC</td
							>
							<td class="px-4 py-3 text-xs text-primary">kubectl apply -f .</td>
						</tr>
						<tr class="hover:bg-muted/10">
							<td class="px-4 py-3 font-sans font-medium text-foreground">infra/k8s/kube-elasti</td>
							<td class="px-4 py-3"><Badge variant="outline">elasti</Badge></td>
							<td class="px-4 py-3 font-sans text-muted-foreground"
								>Elasti Controller, ElastiService CRD</td
							>
							<td class="px-4 py-3 text-xs text-primary">./setup.sh</td>
						</tr>
					</tbody>
				</table>
			</div>
		</CardContent>
	</Card>
</div>
