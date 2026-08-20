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
		CheckCircle2,
		Terminal,
		ArrowRight,
		Info,
		FileText,
		PlayCircle,
		Globe,
		Box,
		Database,
		HelpCircle,
		Code2,
		RefreshCw,
		Network,
		Layers
	} from 'lucide-svelte';
</script>

<svelte:head>
	<title>User & Developer Guide | Sh8t El5msa Platform Docs</title>
</svelte:head>

<div class="space-y-8">
	<!-- Header -->
	<div class="space-y-2">
		<h1
			class="bg-gradient-to-r from-foreground via-foreground to-foreground/80 bg-clip-text text-2xl font-bold tracking-tight text-transparent lg:text-3xl"
		>
			User & Operations Guide
		</h1>
		<p class="max-w-4xl text-base leading-relaxed text-muted-foreground/90">
			Complete walkthrough to register, build, and dynamically deploy your student apps and database
			instances inside the platform cluster.
		</p>
	</div>

	<!-- 1. General Deployment Concept -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-1.5 pb-3">
			<CardTitle class="flex items-center gap-2.5 text-lg font-bold text-foreground">
				<Globe class="h-5 w-5 text-indigo-500" />
				Understanding Deployment Types
			</CardTitle>
			<CardDescription class="text-sm font-medium text-muted-foreground/85">
				The platform matches your code target with the appropriate runtime container setup.
			</CardDescription>
		</CardHeader>
		<CardContent class="space-y-4 text-sm leading-relaxed text-muted-foreground/90">
			<p>Before onboard repositories, determine which application type fits your code workflow:</p>

			<div class="grid gap-6 pt-2 md:grid-cols-3">
				<!-- Server Option -->
				<div class="flex flex-col space-y-3 rounded-xl border border-border/40 bg-muted/5 p-5">
					<div class="flex items-center gap-2 font-bold text-foreground">
						<PlayCircle class="h-5 w-5 text-indigo-500" />
						Server App
					</div>
					<p class="text-sm text-muted-foreground">
						Backend servers (Spring Boot, Express, FastAPI, Go Gin) requiring a custom Dockerfile.
						Momiji compiles images via Kaniko and mounts dynamic ingress HTTP routes.
					</p>
				</div>

				<!-- Static Option -->
				<div class="flex flex-col space-y-3 rounded-xl border border-border/40 bg-muted/5 p-5">
					<div class="flex items-center gap-2 font-bold text-foreground">
						<Globe class="h-5 w-5 text-emerald-500" />
						Static Site
					</div>
					<p class="text-sm text-muted-foreground">
						Client web apps (Vite, React, Vue, SvelteKit). Momiji compiles the client bundle and
						serves the output directory directly via an optimized Nginx edge proxy backed by S3.
					</p>
				</div>

				<!-- Docker Image -->
				<div class="flex flex-col space-y-3 rounded-xl border border-border/40 bg-muted/5 p-5">
					<div class="flex items-center gap-2 font-bold text-foreground">
						<Box class="h-5 w-5 text-purple-500" />
						Docker Image
					</div>
					<p class="text-sm text-muted-foreground">
						Pre-compiled container images from external OCI registries (DockerHub, GHCR). Directly
						provisioned as Kubernetes deployments without invoking Kaniko builds.
					</p>
				</div>
			</div>
		</CardContent>
	</Card>

	<!-- 2. Step-by-Step App Creation -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-1.5 pb-3">
			<CardTitle class="flex items-center gap-2.5 text-lg font-bold text-foreground">
				<CheckCircle2 class="h-5 w-5 text-emerald-500" />
				Step-by-Step Application Onboarding
			</CardTitle>
			<CardDescription class="text-sm text-muted-foreground/85">
				How to link git repositories, inject variables, and trigger your first automated build.
			</CardDescription>
		</CardHeader>
		<CardContent class="space-y-6 text-sm leading-relaxed text-muted-foreground/90">
			<!-- Step 1 -->
			<div class="space-y-2.5">
				<div class="flex items-center gap-3 text-base font-bold text-foreground">
					<span
						class="flex h-6 w-6 items-center justify-center rounded-full bg-primary/10 text-xs font-bold text-primary"
						>1</span
					>
					Select Your GitHub Repository
				</div>
				<p class="pl-9">
					Navigate to the dashboard and click <strong>Create Application</strong>. Ensure your
					GitHub account is linked. Choose your repository from the populated list and select the
					target branch (e.g., <code>main</code> or <code>master</code>).
				</p>
			</div>

			<hr class="my-3 border-border/30" />

			<!-- Step 2 -->
			<div class="space-y-2.5">
				<div class="flex items-center gap-3 text-base font-bold text-foreground">
					<span
						class="flex h-6 w-6 items-center justify-center rounded-full bg-primary/10 text-xs font-bold text-primary"
						>2</span
					>
					Configure Runtime Parameters
				</div>
				<div class="space-y-2.5 pl-9">
					<p>Specify the build parameters according to your deployment type:</p>
					<ul class="list-disc space-y-1.5 pl-5">
						<li>
							<strong>Server configs:</strong> Provide the Dockerfile path (defaults to
							<code>./Dockerfile</code>). Specify the service Port matching your container's
							internal listener port.
						</li>
						<li>
							<strong>Static configs:</strong> Define the Build Command (e.g.
							<code>npm run build</code>) and the Output Directory (e.g. <code>dist</code> or
							<code>build</code>).
						</li>
						<li>
							<strong>Docker image configs:</strong> Provide the image reference string (e.g.
							<code>postgres:16-alpine</code>).
						</li>
					</ul>
				</div>
			</div>

			<hr class="my-3 border-border/30" />

			<!-- Step 3 -->
			<div class="space-y-2.5">
				<div class="flex items-center gap-3 text-base font-bold text-foreground">
					<span
						class="flex h-6 w-6 items-center justify-center rounded-full bg-primary/10 text-xs font-bold text-primary"
						>3</span
					>
					Configure Env Variables & App Secrets
				</div>
				<p class="pl-9">
					Add key-value coordinates under the <strong>Environment Variables</strong> accordion settings.
					These are encrypted immediately using AES-256 GCM key controls at-rest in the DB, and decrypted
					dynamically to mount as secure, cluster-internal environment mappings.
				</p>
			</div>

			<hr class="my-3 border-border/30" />

			<!-- Step 4 -->
			<div class="space-y-2.5">
				<div class="flex items-center gap-3 text-base font-bold text-foreground">
					<span
						class="flex h-6 w-6 items-center justify-center rounded-full bg-primary/10 text-xs font-bold text-primary"
						>4</span
					>
					Dynamic Database Provisioning
				</div>
				<p class="pl-9">
					If your app requires relational storage, navigate to the <strong>Databases</strong>
					console and click <strong>New Database</strong>. Select PostgreSQL or MySQL, define your
					DB Name, Username, and Password, and link it to your target application. Momiji will
					provision a secure database instance on the fly and make connection endpoints accessible.
				</p>
			</div>
		</CardContent>
	</Card>

	<!-- 3. Popular Database ORM Configs -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-1.5 pb-3">
			<div
				class="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-blue-500/10 dark:bg-blue-500/5"
			>
				<Database class="h-5 w-5 text-blue-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-lg font-bold text-foreground"
					>Database Connection & ORM Recipes</CardTitle
				>
				<CardDescription class="text-sm text-muted-foreground/80"
					>Copy-paste connection patterns for Prisma, Drizzle, Spring Data, and SQLAlchemy.</CardDescription
				>
			</div>
		</CardHeader>
		<CardContent class="space-y-6 text-sm leading-relaxed text-muted-foreground/90">
			<p>
				When you provision a database in the <code>databases</code> namespace, the platform provides internal
				cluster connection strings:
			</p>
			<div
				class="space-y-1.5 rounded-lg border border-border/40 bg-muted/20 p-3 font-mono text-xs text-foreground"
			>
				# PostgreSQL Internal Connection String<br />
				postgres://&lt;username&gt;:&lt;password&gt;@postgres-0.databases.svc.cluster.local:5432/&lt;database_name&gt;<br
				/><br />
				# MySQL Internal Connection String<br />
				mysql://&lt;username&gt;:&lt;password&gt;@mysql-0.databases.svc.cluster.local:3306/&lt;database_name&gt;
			</div>

			<div class="grid gap-4 md:grid-cols-2">
				<!-- Prisma -->
				<div class="space-y-2 rounded-xl border border-border/40 bg-muted/10 p-4">
					<div class="flex items-center justify-between">
						<span class="font-bold text-foreground">1. Prisma (schema.prisma)</span>
						<Badge variant="outline" class="font-mono text-[10px]">Node.js</Badge>
					</div>
					<pre
						class="overflow-x-auto rounded-lg bg-background p-3 font-mono text-xs text-foreground"><code
							>datasource db &#123;
  provider = "postgresql"
  url      = env("DATABASE_URL")
&#125;

generator client &#123;
  provider = "prisma-client-js"
&#125;</code
						></pre>
				</div>

				<!-- Drizzle ORM -->
				<div class="space-y-2 rounded-xl border border-border/40 bg-muted/10 p-4">
					<div class="flex items-center justify-between">
						<span class="font-bold text-foreground">2. Drizzle ORM (TypeScript)</span>
						<Badge variant="outline" class="font-mono text-[10px]">TypeScript</Badge>
					</div>
					<pre
						class="overflow-x-auto rounded-lg bg-background p-3 font-mono text-xs text-foreground"><code
							>import &#123; drizzle &#125; from 'drizzle-orm/node-postgres';
import &#123; Pool &#125; from 'pg';

const pool = new Pool(&#123;
  connectionString: process.env.DATABASE_URL
&#125;);
export const db = drizzle(pool);</code
						></pre>
				</div>

				<!-- Spring Boot JPA -->
				<div class="space-y-2 rounded-xl border border-border/40 bg-muted/10 p-4">
					<div class="flex items-center justify-between">
						<span class="font-bold text-foreground"
							>3. Spring Data JPA (application.properties)</span
						>
						<Badge variant="outline" class="font-mono text-[10px]">Java</Badge>
					</div>
					<pre
						class="overflow-x-auto rounded-lg bg-background p-3 font-mono text-xs text-foreground"><code
							>spring.datasource.url=jdbc:postgresql://postgres-0.databases.svc.cluster.local:5432/$&#123;DB_NAME&#125;
spring.datasource.username=$&#123;DB_USER&#125;
spring.datasource.password=$&#123;DB_PASS&#125;
spring.jpa.hibernate.ddl-auto=update</code
						></pre>
				</div>

				<!-- SQLAlchemy -->
				<div class="space-y-2 rounded-xl border border-border/40 bg-muted/10 p-4">
					<div class="flex items-center justify-between">
						<span class="font-bold text-foreground">4. Python SQLAlchemy (database.py)</span>
						<Badge variant="outline" class="font-mono text-[10px]">Python</Badge>
					</div>
					<pre
						class="overflow-x-auto rounded-lg bg-background p-3 font-mono text-xs text-foreground"><code
							>import os
from sqlalchemy import create_engine
from sqlalchemy.orm import sessionmaker

DATABASE_URL = os.getenv("DATABASE_URL")
engine = create_engine(DATABASE_URL)
SessionLocal = sessionmaker(autocommit=False, autoflush=False, bind=engine)</code
						></pre>
				</div>
			</div>
		</CardContent>
	</Card>

	<!-- 4. Frequently Asked Questions & Gotchas -->
	<Card class="border-border/40 bg-card shadow-sm">
		<CardHeader class="space-y-1.5 pb-3">
			<div
				class="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-amber-500/10 dark:bg-amber-500/5"
			>
				<HelpCircle class="h-5 w-5 text-amber-500" />
			</div>
			<div class="flex flex-col">
				<CardTitle class="text-lg font-bold text-foreground"
					>Frequently Asked Questions & Common Gotchas</CardTitle
				>
				<CardDescription class="text-sm text-muted-foreground/80"
					>Solutions to common developer stumbling blocks during deployment and networking.</CardDescription
				>
			</div>
		</CardHeader>
		<CardContent class="space-y-5 text-sm leading-relaxed text-muted-foreground/90">
			<!-- Q1: localhost:3000 vs 0.0.0.0 -->
			<div class="space-y-2 rounded-xl border border-border/40 bg-muted/10 p-4.5">
				<h4 class="font-bold text-foreground">
					Why does my application return 503 or fail to receive traffic when listening on <code
						>localhost:3000</code
					>?
				</h4>
				<p class="text-sm text-muted-foreground">
					<strong>Root Cause:</strong> In containerized environments, binding to
					<code>localhost</code>
					or <code>127.0.0.1</code> restricts connections strictly to the container's internal loopback
					interface. Kubernetes service proxies cannot route incoming cluster traffic to loopback listeners.
				</p>
				<p class="text-sm text-muted-foreground">
					<strong>Solution:</strong> Configure your server framework to bind to host
					<code>0.0.0.0</code> (all network interfaces).
				</p>
				<div class="rounded-lg bg-background p-2.5 font-mono text-xs text-foreground">
					# Express / Fastify (Node.js)<br />
					app.listen(3000, '0.0.0.0');<br /><br />
					# FastAPI / Uvicorn (Python)<br />
					uvicorn main:app --host 0.0.0.0 --port 8000<br /><br />
					# Vite / SvelteKit / Next.js<br />
					vite preview --host 0.0.0.0 --port 3000
				</div>
			</div>

			<!-- Q2: Triggering manual redeploy -->
			<div class="space-y-2 rounded-xl border border-border/40 bg-muted/10 p-4.5">
				<h4 class="font-bold text-foreground">
					How do I trigger an immediate redeployment without pushing a new git commit?
				</h4>
				<p class="text-sm text-muted-foreground">
					Navigate to your application details page in the dashboard and click the <strong
						>Redeploy</strong
					> button in the top action bar. Alternatively, issue an authenticated HTTP request:
				</p>
				<div class="rounded-lg bg-background p-2.5 font-mono text-xs text-foreground">
					curl -X POST
					http://crud.sh8t-el5msa.svc.cluster.local:8080/api/v1/apps/&lt;app_id&gt;/deployments \<br
					/>
					&nbsp;&nbsp;-H "Authorization: Bearer &lt;YOUR_JWT_TOKEN&gt;"
				</div>
				<p class="text-xs text-muted-foreground">
					Momiji will immediately spawn a new Kaniko build job pulling the latest commit on your
					tracked branch.
				</p>
			</div>

			<!-- Q3: Terminal timeout -->
			<div class="space-y-2 rounded-xl border border-border/40 bg-muted/10 p-4.5">
				<h4 class="font-bold text-foreground">
					Why did my browser terminal session close after 10 minutes?
				</h4>
				<p class="text-sm text-muted-foreground">
					<strong>Root Cause:</strong> The Bun/Hono WebSocket gateway enforces a
					<strong>10-minute idle timeout</strong>. This prevents abandoned browser tabs from
					exhausting TTY pseudo-terminals on running containers and cluster resources.
				</p>
				<p class="text-sm text-muted-foreground">
					<strong>Solution:</strong> Press
					<kbd
						class="rounded border border-border bg-muted px-1.5 py-0.5 font-mono text-xs text-foreground"
						>Enter</kbd
					> periodically to send heartbeat activity. If the socket closes, simply refresh the terminal
					page to mint a fresh single-use session ticket.
				</p>
			</div>

			<!-- Q4: Scale-to-zero cold starts -->
			<div class="space-y-2 rounded-xl border border-border/40 bg-muted/10 p-4.5">
				<h4 class="font-bold text-foreground">
					How does scale-to-zero work on the first HTTP request (cold start)?
				</h4>
				<p class="text-sm text-muted-foreground">
					When an application receives zero traffic for <strong>300 seconds (5 minutes)</strong>,
					the <strong>Kube-Elasti</strong> controller scales the deployment down to 0 replicas to free
					cluster memory.
				</p>
				<p class="text-sm text-muted-foreground">
					When a user sends an HTTP request to your domain:
				</p>
				<ol class="list-decimal space-y-1 pl-5 text-xs text-muted-foreground">
					<li>
						Envoy Gateway receives the HTTP connection and detects that no backend pods are
						currently active.
					</li>
					<li>
						The active request metric triggers Kube-Elasti to immediately scale the deployment from
						0 to 1 replica.
					</li>
					<li>
						Envoy's <code>BackendTrafficPolicy</code> automatically holds and retries the connection (up
						to 5 retries with exponential backoff) while the container boots up.
					</li>
					<li>
						The user's request completes seamlessly in ~2 to 3 seconds without returning an error.
					</li>
				</ol>
			</div>
		</CardContent>
	</Card>
</div>
