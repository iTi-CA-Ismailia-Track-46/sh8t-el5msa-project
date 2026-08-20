<script lang="ts">
	import { goto, invalidateAll } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { createApiClient } from '$lib/api/client';
	import { createDatabase, deleteDatabase } from '$lib/api/databases';
	import { ApiError } from '$lib/api/error';
	import { Button } from '$lib/components/ui/button';
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Input } from '$lib/components/ui/input';
	import { Label } from '$lib/components/ui/label';
	import { SelectContent, SelectItem, SelectTrigger, Root } from '$lib/components/ui/select';
	import * as Tabs from '$lib/components/ui/tabs';
	import { getRelativeTime } from '$lib/utils/time';
	import { toast } from 'svelte-sonner';
	import { Check, Copy, Database, Plus, Trash2, Code2, Key } from 'lucide-svelte';
	import type { components } from '$lib/types/generated';
	import { showApiErrorToast } from '$lib/utils/toast.js';
	import * as Dialog from '$lib/components/ui/dialog';
	import * as AlertDialog from '$lib/components/ui/alert-dialog';

	let { data } = $props();
	const api = createApiClient(fetch);

	const databases = $derived(data.databases ?? []);
	const loadFailed = $derived(Boolean(data.loadFailed));

	let newDbName = $state('');
	let newDbType = $state<'POSTGRES' | 'MYSQL'>('POSTGRES');
	let creating = $state(false);
	let deletingId = $state<number | null>(null);
	let dbToDelete = $state<components['schemas']['DatabaseListItemDto'] | null>(null);
	let copiedKey = $state<string | null>(null);
	let createdDbCredentials = $state<components['schemas']['DatabaseDto'] | null>(null);
	let activeSnippetTab = $state('uri');

	const connectionUrl = $derived.by(() => {
		if (!createdDbCredentials) return '';
		const proto = createdDbCredentials.dbType?.toLowerCase() === 'mysql' ? 'mysql' : 'postgresql';
		return `${proto}://${createdDbCredentials.username}:${createdDbCredentials.password}@${createdDbCredentials.host}:${createdDbCredentials.port}/${createdDbCredentials.dbName}`;
	});

	const envSnippet = $derived.by(() => {
		if (!createdDbCredentials) return '';
		return `DATABASE_URL="${connectionUrl}"\nDB_HOST="${createdDbCredentials.host}"\nDB_PORT="${createdDbCredentials.port}"\nDB_USER="${createdDbCredentials.username}"\nDB_PASSWORD="${createdDbCredentials.password}"\nDB_NAME="${createdDbCredentials.dbName}"`;
	});

	const prismaSnippet = $derived.by(() => {
		if (!createdDbCredentials) return '';
		const provider =
			createdDbCredentials.dbType?.toLowerCase() === 'mysql' ? 'mysql' : 'postgresql';
		return `// schema.prisma\ndatasource db {\n  provider = "${provider}"\n  url      = env("DATABASE_URL")\n}\n\ngenerator client {\n  provider = "prisma-client-js"\n}`;
	});

	const drizzleSnippet = $derived.by(() => {
		if (!createdDbCredentials) return '';
		if (createdDbCredentials.dbType?.toLowerCase() === 'mysql') {
			return `// db.ts\nimport { drizzle } from 'drizzle-orm/mysql2';\nimport mysql from 'mysql2/promise';\n\nconst pool = mysql.createPool(process.env.DATABASE_URL!);\nexport const db = drizzle(pool);`;
		}
		return `// db.ts\nimport { drizzle } from 'drizzle-orm/node-postgres';\nimport { Pool } from 'pg';\n\nconst pool = new Pool({\n  connectionString: process.env.DATABASE_URL\n});\nexport const db = drizzle(pool);`;
	});

	const springSnippet = $derived.by(() => {
		if (!createdDbCredentials) return '';
		const driver = createdDbCredentials.dbType?.toLowerCase() === 'mysql' ? 'mysql' : 'postgresql';
		return `# application.properties\nspring.datasource.url=jdbc:${driver}://${createdDbCredentials.host}:${createdDbCredentials.port}/${createdDbCredentials.dbName}\nspring.datasource.username=${createdDbCredentials.username}\nspring.datasource.password=${createdDbCredentials.password}\nspring.jpa.hibernate.ddl-auto=update`;
	});

	const pythonSnippet = $derived.by(() => {
		if (!createdDbCredentials) return '';
		return `# database.py\nimport os\nfrom sqlalchemy import create_engine\nfrom sqlalchemy.orm import sessionmaker\n\nDATABASE_URL = os.getenv("DATABASE_URL", "${connectionUrl}")\nengine = create_engine(DATABASE_URL)\nSessionLocal = sessionmaker(autocommit=False, autoflush=False, bind=engine)`;
	});

	const onCreate = async () => {
		const name = newDbName.trim();
		if (!name) {
			toast.error('Database name is required');
			return;
		}

		creating = true;
		try {
			const db = await createDatabase(api, { dbName: name, dbType: newDbType });
			newDbName = '';
			createdDbCredentials = db;
			await invalidateAll();
		} catch (err) {
			if (err instanceof ApiError && err.status === 401) {
				await goto(resolve('/login'));
				return;
			}
			showApiErrorToast(err, 'Failed to create database');
		} finally {
			creating = false;
		}
	};

	const onDelete = async (db: components['schemas']['DatabaseListItemDto']) => {
		if (!db.id) return;

		deletingId = db.id;
		try {
			await deleteDatabase(api, db.id);
			toast.success('Database deleted');
			await invalidateAll();
		} catch (err) {
			if (err instanceof ApiError && err.status === 401) {
				await goto(resolve('/login'));
				return;
			}
			showApiErrorToast(err, 'Failed to delete database');
		} finally {
			deletingId = null;
			dbToDelete = null;
		}
	};

	const copyToClipboard = async (text: string, key: string) => {
		try {
			await navigator.clipboard.writeText(text);
			copiedKey = key;
			toast.success('Copied to clipboard');
			setTimeout(() => {
				copiedKey = null;
			}, 2000);
		} catch (err) {
			showApiErrorToast(err, 'Failed to copy');
		}
	};
</script>

<div class="mx-auto w-full max-w-6xl space-y-6">
	<div class="flex flex-wrap items-center justify-between gap-4">
		<div>
			<h1 class="text-3xl font-semibold text-foreground">Databases</h1>
			<p class="mt-1 text-sm text-muted-foreground">Provision and manage database instances.</p>
		</div>
	</div>

	<Card class="bg-card/70">
		<CardHeader>
			<CardTitle class="flex items-center gap-2">
				<Database class="h-5 w-5" />
				Create Database
			</CardTitle>
			<CardDescription>Spin up a PostgreSQL or MySQL database for your apps.</CardDescription>
		</CardHeader>
		<CardContent class="grid gap-4 md:grid-cols-[1fr_200px_auto]">
			<div class="space-y-2">
				<Label for="db-name">Database Name</Label>
				<Input id="db-name" placeholder="my-database" bind:value={newDbName} disabled={creating} />
			</div>
			<div class="space-y-2">
				<Label for="db-type">Database Type</Label>
				<Root type="single" bind:value={newDbType}>
					<SelectTrigger id="db-type" class="w-full">
						<span>{newDbType === 'POSTGRES' ? 'PostgreSQL' : 'MySQL'}</span>
					</SelectTrigger>
					<SelectContent>
						<SelectItem value="POSTGRES">PostgreSQL</SelectItem>
						<SelectItem value="MYSQL">MySQL</SelectItem>
					</SelectContent>
				</Root>
			</div>
			<div class="flex items-end">
				<Button class="w-full gap-2" onclick={onCreate} disabled={creating}>
					<Plus class="h-4 w-4" />
					{creating ? 'Creating...' : 'Create'}
				</Button>
			</div>
		</CardContent>
	</Card>

	<Card class="bg-card/70">
		<CardHeader>
			<CardTitle>Database Inventory</CardTitle>
			<CardDescription>View connection details and remove unused databases.</CardDescription>
		</CardHeader>
		<CardContent>
			{#if loadFailed}
				<div class="py-8 text-sm text-muted-foreground">Unable to load databases right now.</div>
			{:else if databases.length === 0}
				<div class="py-8 text-sm text-muted-foreground">
					No databases yet. Create your first database to get started.
				</div>
			{:else}
				<div class="overflow-x-auto rounded-lg border border-border/60">
					<table class="w-full text-left text-sm">
						<thead>
							<tr
								class="border-b bg-muted/40 text-xs font-semibold tracking-wide text-muted-foreground uppercase"
							>
								<th class="px-4 py-3">Name</th>
								<th class="px-4 py-3 text-center">Type</th>
								<th class="px-4 py-3">Host</th>
								<th class="px-4 py-3 text-center">Port</th>
								<th class="px-4 py-3">Username</th>
								<th class="px-4 py-3">Connection URL</th>
								<th class="px-4 py-3 text-right">Created</th>
								<th class="px-4 py-3 text-right">Actions</th>
							</tr>
						</thead>
						<tbody class="divide-y divide-border/60">
							{#each databases as db (db.id)}
								<tr class="transition hover:bg-muted/40">
									<td class="px-4 py-3">
										<p class="font-medium text-foreground">{db.dbName || '—'}</p>
										<p class="text-xs text-muted-foreground">ID: {db.id ?? '—'}</p>
									</td>
									<td class="px-4 py-3 text-center">
										<span
											class="rounded-full border border-border/60 bg-muted px-2 py-0.5 text-xs font-semibold"
										>
											{db.dbType || '—'}
										</span>
									</td>
									<td class="px-4 py-3 text-sm text-muted-foreground">{db.host || '—'}</td>
									<td class="px-4 py-3 text-center text-sm text-muted-foreground">
										{db.port ?? '—'}
									</td>
									<td class="px-4 py-3 text-sm text-muted-foreground">
										{db.username || '—'}
									</td>
									<td class="px-4 py-3">
										{#if db.connectionUrl}
											<div class="flex items-center gap-2">
												<code class="rounded bg-muted px-2 py-1 text-xs text-foreground">
													{db.connectionUrl}
												</code>
												<Button
													variant="ghost"
													size="icon-xs"
													aria-label="Copy connection URL"
													onclick={() => copyToClipboard(db.connectionUrl || '', `conn-${db.id}`)}
												>
													{#if copiedKey === `conn-${db.id}`}
														<Check class="h-3.5 w-3.5 text-primary" />
													{:else}
														<Copy class="h-3.5 w-3.5" />
													{/if}
												</Button>
											</div>
										{:else}
											<span class="text-sm text-muted-foreground">—</span>
										{/if}
									</td>
									<td class="px-4 py-3 text-right text-sm text-muted-foreground">
										{db.createdAt ? getRelativeTime(db.createdAt) : '—'}
									</td>
									<td class="px-4 py-3 text-right">
										<Button
											variant="ghost"
											size="icon-xs"
											onclick={() => (dbToDelete = db)}
											disabled={deletingId === db.id || creating}
											class="text-destructive hover:text-destructive"
										>
											<span class="sr-only">Delete</span>
											<Trash2 class="h-4 w-4" />
										</Button>
									</td>
								</tr>
							{/each}
						</tbody>
					</table>
				</div>
			{/if}
		</CardContent>
	</Card>

	<AlertDialog.Root
		open={dbToDelete !== null}
		onOpenChange={(open) => {
			if (!open) dbToDelete = null;
		}}
	>
		<AlertDialog.Content>
			<AlertDialog.Header>
				<AlertDialog.Title>Delete {dbToDelete?.dbName || 'database'}?</AlertDialog.Title>
				<AlertDialog.Description>
					Are you sure you want to delete the database "{dbToDelete?.dbName}"? This action cannot be
					undone.
				</AlertDialog.Description>
			</AlertDialog.Header>
			<AlertDialog.Footer>
				<AlertDialog.Cancel>Cancel</AlertDialog.Cancel>
				<AlertDialog.Action
					variant="destructive"
					onclick={() => dbToDelete && onDelete(dbToDelete)}
				>
					Confirm Delete
				</AlertDialog.Action>
			</AlertDialog.Footer>
		</AlertDialog.Content>
	</AlertDialog.Root>

	<Dialog.Root
		open={createdDbCredentials !== null}
		onOpenChange={(open) => {
			if (!open) createdDbCredentials = null;
		}}
	>
		<Dialog.Content class="sm:max-w-2xl lg:max-w-3xl">
			<Dialog.Header>
				<Dialog.Title class="flex items-center gap-2 text-xl font-bold">
					<Database class="h-5 w-5 text-emerald-500" />
					Database Created Successfully
				</Dialog.Title>
				<Dialog.Description>
					Your database is ready. Copy the connection string or framework configuration snippet
					below. This is the only time your password will be shown.
				</Dialog.Description>
			</Dialog.Header>
			{#if createdDbCredentials}
				<div class="space-y-4 pt-2">
					<!-- Quick credentials summary banner -->
					<div
						class="grid grid-cols-2 gap-3 rounded-lg border border-border/40 bg-muted/20 p-3 text-xs"
					>
						<div>
							<span class="text-muted-foreground">Database:</span>
							<span class="ml-1.5 font-mono font-semibold text-foreground"
								>{createdDbCredentials.dbName}</span
							>
						</div>
						<div>
							<span class="text-muted-foreground">Username:</span>
							<span class="ml-1.5 font-mono font-semibold text-foreground"
								>{createdDbCredentials.username}</span
							>
						</div>
						<div>
							<span class="text-muted-foreground">Password:</span>
							<span class="ml-1.5 font-mono font-semibold text-foreground"
								>{createdDbCredentials.password}</span
							>
						</div>
						<div>
							<span class="text-muted-foreground">Port:</span>
							<span class="ml-1.5 font-mono font-semibold text-foreground"
								>{createdDbCredentials.port}</span
							>
						</div>
					</div>

					<!-- Supabase-style Framework Connection Snippets -->
					<div class="space-y-2">
						<Label class="text-xs font-semibold text-muted-foreground uppercase"
							>Connection Snippets</Label
						>
						<Tabs.Root bind:value={activeSnippetTab} class="w-full">
							<Tabs.List class="grid h-9 grid-cols-3 md:grid-cols-6">
								<Tabs.Trigger value="uri" class="text-xs">URI</Tabs.Trigger>
								<Tabs.Trigger value="env" class="text-xs">.env</Tabs.Trigger>
								<Tabs.Trigger value="prisma" class="text-xs">Prisma</Tabs.Trigger>
								<Tabs.Trigger value="drizzle" class="text-xs">Drizzle</Tabs.Trigger>
								<Tabs.Trigger value="spring" class="text-xs">Spring</Tabs.Trigger>
								<Tabs.Trigger value="python" class="text-xs">Python</Tabs.Trigger>
							</Tabs.List>

							<div class="relative mt-2">
								<Tabs.Content value="uri" class="mt-0">
									<div class="relative">
										<pre
											class="overflow-x-auto rounded-lg border border-border/50 bg-muted/30 p-3.5 pr-12 font-mono text-xs text-foreground"><code
												>{connectionUrl}</code
											></pre>
										<Button
											variant="ghost"
											size="icon-xs"
											class="absolute top-2.5 right-2.5"
											onclick={() => copyToClipboard(connectionUrl, 'snippet-uri')}
										>
											{#if copiedKey === 'snippet-uri'}
												<Check class="h-3.5 w-3.5 text-primary" />
											{:else}
												<Copy class="h-3.5 w-3.5" />
											{/if}
										</Button>
									</div>
								</Tabs.Content>

								<Tabs.Content value="env" class="mt-0">
									<div class="relative">
										<pre
											class="overflow-x-auto rounded-lg border border-border/50 bg-muted/30 p-3.5 pr-12 font-mono text-xs text-foreground"><code
												>{envSnippet}</code
											></pre>
										<Button
											variant="ghost"
											size="icon-xs"
											class="absolute top-2.5 right-2.5"
											onclick={() => copyToClipboard(envSnippet, 'snippet-env')}
										>
											{#if copiedKey === 'snippet-env'}
												<Check class="h-3.5 w-3.5 text-primary" />
											{:else}
												<Copy class="h-3.5 w-3.5" />
											{/if}
										</Button>
									</div>
								</Tabs.Content>

								<Tabs.Content value="prisma" class="mt-0">
									<div class="relative">
										<pre
											class="overflow-x-auto rounded-lg border border-border/50 bg-muted/30 p-3.5 pr-12 font-mono text-xs text-foreground"><code
												>{prismaSnippet}</code
											></pre>
										<Button
											variant="ghost"
											size="icon-xs"
											class="absolute top-2.5 right-2.5"
											onclick={() => copyToClipboard(prismaSnippet, 'snippet-prisma')}
										>
											{#if copiedKey === 'snippet-prisma'}
												<Check class="h-3.5 w-3.5 text-primary" />
											{:else}
												<Copy class="h-3.5 w-3.5" />
											{/if}
										</Button>
									</div>
								</Tabs.Content>

								<Tabs.Content value="drizzle" class="mt-0">
									<div class="relative">
										<pre
											class="overflow-x-auto rounded-lg border border-border/50 bg-muted/30 p-3.5 pr-12 font-mono text-xs text-foreground"><code
												>{drizzleSnippet}</code
											></pre>
										<Button
											variant="ghost"
											size="icon-xs"
											class="absolute top-2.5 right-2.5"
											onclick={() => copyToClipboard(drizzleSnippet, 'snippet-drizzle')}
										>
											{#if copiedKey === 'snippet-drizzle'}
												<Check class="h-3.5 w-3.5 text-primary" />
											{:else}
												<Copy class="h-3.5 w-3.5" />
											{/if}
										</Button>
									</div>
								</Tabs.Content>

								<Tabs.Content value="spring" class="mt-0">
									<div class="relative">
										<pre
											class="overflow-x-auto rounded-lg border border-border/50 bg-muted/30 p-3.5 pr-12 font-mono text-xs text-foreground"><code
												>{springSnippet}</code
											></pre>
										<Button
											variant="ghost"
											size="icon-xs"
											class="absolute top-2.5 right-2.5"
											onclick={() => copyToClipboard(springSnippet, 'snippet-spring')}
										>
											{#if copiedKey === 'snippet-spring'}
												<Check class="h-3.5 w-3.5 text-primary" />
											{:else}
												<Copy class="h-3.5 w-3.5" />
											{/if}
										</Button>
									</div>
								</Tabs.Content>

								<Tabs.Content value="python" class="mt-0">
									<div class="relative">
										<pre
											class="overflow-x-auto rounded-lg border border-border/50 bg-muted/30 p-3.5 pr-12 font-mono text-xs text-foreground"><code
												>{pythonSnippet}</code
											></pre>
										<Button
											variant="ghost"
											size="icon-xs"
											class="absolute top-2.5 right-2.5"
											onclick={() => copyToClipboard(pythonSnippet, 'snippet-python')}
										>
											{#if copiedKey === 'snippet-python'}
												<Check class="h-3.5 w-3.5 text-primary" />
											{:else}
												<Copy class="h-3.5 w-3.5" />
											{/if}
										</Button>
									</div>
								</Tabs.Content>
							</div>
						</Tabs.Root>
					</div>
				</div>
			{/if}
			<Dialog.Footer showCloseButton={true} />
		</Dialog.Content>
	</Dialog.Root>
</div>
