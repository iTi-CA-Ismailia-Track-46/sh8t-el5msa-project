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
	import { getRelativeTime } from '$lib/utils/time';
	import { toast } from 'svelte-sonner';
	import { Check, Copy, Database, Plus, Trash2 } from 'lucide-svelte';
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

<div class="mx-auto max-w-6xl space-y-6">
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
		... }} >
		<Dialog.Content>
			<Dialog.Header>
				<Dialog.Title>Database Created Successfully</Dialog.Title>
				<Dialog.Description>
					Here are your database credentials. This is the only time they will be shown.
				</Dialog.Description>
			</Dialog.Header>
			{#if createdDbCredentials}
				<div class="space-y-4 pt-4">
					<div class="space-y-1">
						<Label>Password</Label>
						<div class="flex items-center gap-2">
							<Input value={createdDbCredentials.password} readonly />
							<Button
								variant="outline"
								size="icon"
								onclick={() => copyToClipboard(createdDbCredentials!.password || '', 'pwd')}
							>
								<Copy class="h-4 w-4" />
							</Button>
						</div>
					</div>
					<div class="space-y-1">
						<Label>Connection URL</Label>
						<div class="flex items-center gap-2">
							<Input
								value={`${createdDbCredentials.dbType?.toLowerCase()}://${createdDbCredentials.username}:${createdDbCredentials.password}@${createdDbCredentials.host}:${createdDbCredentials.port}/${createdDbCredentials.dbName}`}
								readonly
							/>
							<Button
								variant="outline"
								size="icon"
								onclick={() =>
									copyToClipboard(
										`${createdDbCredentials!.dbType?.toLowerCase()}://${createdDbCredentials!.username}:${createdDbCredentials!.password}@${createdDbCredentials!.host}:${createdDbCredentials!.port}/${createdDbCredentials!.dbName}`,
										'url'
									)}
							>
								<Copy class="h-4 w-4" />
							</Button>
						</div>
					</div>
				</div>
			{/if}
			<Dialog.Footer showCloseButton={true} />
		</Dialog.Content>
	</Dialog.Root>
</div>
