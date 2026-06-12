<script lang="ts">
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { page } from '$app/state';
	import {
		deleteApp,
		deleteAppEnvVar,
		getAppEnvVars,
		setAppEnvVar,
		updateApp
	} from '$lib/api/apps';
	import { ApiError } from '$lib/api/error';
	import * as AlertDialog from '$lib/components/ui/alert-dialog';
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
	import { Skeleton } from '$lib/components/ui/skeleton';
	import { toast } from 'svelte-sonner';
	import { Check, Copy, Eye, EyeOff, Trash2 } from 'lucide-svelte';
	import type { components } from '$lib/types/generated';
	import { createApiClient } from '$lib/api/client';
	import { connectAppDatabase, disconnectAppDatabase } from '$lib/api/databases';
	import { invalidateAll } from '$app/navigation';
	import { showApiErrorToast } from '$lib/utils/toast.js';

	let { data } = $props();
	const details = $derived(data.details);
	const api = createApiClient(fetch);

	let envVarsOverride = $state.raw<components['schemas']['EnvVarDto'][] | null>(null);
	let envVars = $derived(envVarsOverride ?? data.envVars ?? []);
	let appDatabases = $derived(data.appDatabases ?? []);
	let databases = $derived(data.databases ?? []);
	let updating = $state(false);
	let updateError = $state<string | null>(null);

	const app = $derived(details?.app);

	const getBranch = (app: components['schemas']['AppDto'] | undefined): string => {
		if (app?.appConfig && 'gitBranch' in app.appConfig) {
			return app.appConfig.gitBranch as string;
		}
		return '';
	};

	const getRootDirectory = (app: components['schemas']['AppDto'] | undefined): string => {
		if (app?.appConfig && 'rootDirectory' in app.appConfig) {
			return app.appConfig.rootDirectory as string;
		}
		return '';
	};

	const getPort = (app: components['schemas']['AppDto'] | undefined): string => {
		if (app?.appConfig && 'port' in app.appConfig) {
			return (app.appConfig.port as number)?.toString() ?? '';
		}
		return '';
	};

	const getDockerfilePath = (app: components['schemas']['AppDto'] | undefined): string => {
		if (app?.appConfig && 'dockerfilePath' in app.appConfig) {
			return app.appConfig.dockerfilePath as string;
		}
		return '';
	};

	const getBuildCommand = (app: components['schemas']['AppDto'] | undefined): string => {
		if (app?.appConfig && 'buildCommand' in app.appConfig) {
			return app.appConfig.buildCommand as string;
		}
		return '';
	};

	const getOutputDir = (app: components['schemas']['AppDto'] | undefined): string => {
		if (app?.appConfig && 'outputDir' in app.appConfig) {
			return app.appConfig.outputDir as string;
		}
		return '';
	};

	const getImageRef = (app: components['schemas']['AppDto'] | undefined): string => {
		if (app?.appConfig && 'imageRef' in app.appConfig) {
			return app.appConfig.imageRef as string;
		}
		return '';
	};

	let branch = $derived(getBranch(app));
	let rootDirectory = $derived(getRootDirectory(app));
	let port = $derived(getPort(app));
	let dockerfilePath = $derived(getDockerfilePath(app));
	let buildCommand = $derived(getBuildCommand(app));
	let outDir = $derived(getOutputDir(app));
	let imageRef = $derived(getImageRef(app));

	let savingEnvVar = $state(false);
	let deletingEnvVarName = $state<string | null>(null);
	let newEnvVarName = $state('');
	let newEnvVarValue = $state('');
	let copiedKey = $state<string | null>(null);
	let revealed = $state<Record<string, boolean>>({});
	let connectingDatabase = $state(false);
	let disconnectingDbId = $state<number | null>(null);
	let selectedDatabaseId = $state<string>('');
	let newDatabaseAlias = $state('');
	let databaseError = $state<string | null>(null);

	let confirmName = $state('');
	let deleting = $state(false);

	const appName = $derived(details?.app.appName || '');
	const appType = $derived(details?.app.appType || null);
	const canDelete = $derived(appName.length > 0 && confirmName === appName);
	const connectedDbIds = $derived(
		new Set(appDatabases.map((db) => db.id).filter((id): id is number => Boolean(id)))
	);
	const availableDatabases = $derived(
		databases.filter((db) => db.id && !connectedDbIds.has(db.id))
	);

	const onAddEnvVar = async () => {
		const appId = page.params.id;
		const name = newEnvVarName.trim();
		if (!appId) return;
		if (!name) {
			toast.error('Environment variable name is required');
			return;
		}

		savingEnvVar = true;
		try {
			await setAppEnvVar(api, appId, {
				name,
				value: newEnvVarValue
			});
			newEnvVarName = '';
			newEnvVarValue = '';
			await invalidateAll();
			toast.success('Environment variable saved');
		} catch (err) {
			if (err instanceof ApiError && err.status === 401) {
				await goto(resolve('/login'));
				return;
			}
			showApiErrorToast(err, 'Failed to save environment variable');
		} finally {
			savingEnvVar = false;
		}
	};

	const onConnectDatabase = async () => {
		databaseError = null;
		const appId = page.params.id;
		if (!appId) return;

		const dbId = Number(selectedDatabaseId);
		const alias = newDatabaseAlias.trim();

		if (!dbId) {
			databaseError = 'Select a database to connect';
			return;
		}
		if (!alias) {
			databaseError = 'Alias is required';
			return;
		}

		connectingDatabase = true;
		try {
			await connectAppDatabase(api, appId, dbId, alias);
			selectedDatabaseId = '';
			newDatabaseAlias = '';
			await invalidateAll();
			toast.success('Database connected');
		} catch (err) {
			if (err instanceof ApiError && err.status === 401) {
				await goto(resolve('/login'));
				return;
			}
			showApiErrorToast(err, 'Failed to connect database');
		} finally {
			connectingDatabase = false;
		}
	};

	const onDisconnectDatabase = async (dbId: number) => {
		const appId = page.params.id;
		if (!appId) return;

		disconnectingDbId = dbId;
		try {
			await disconnectAppDatabase(api, appId, dbId);
			await invalidateAll();
			toast.success('Database disconnected');
		} catch (err) {
			if (err instanceof ApiError && err.status === 401) {
				await goto(resolve('/login'));
				return;
			}
			showApiErrorToast(err, 'Failed to disconnect database');
		} finally {
			disconnectingDbId = null;
		}
	};

	const onDeleteEnvVar = async (name: string) => {
		const appId = page.params.id;
		if (!appId) return;

		deletingEnvVarName = name;
		try {
			await deleteAppEnvVar(api, appId, name);
			await invalidateAll();
			toast.success('Environment variable removed');
		} catch (err) {
			if (err instanceof ApiError && err.status === 401) {
				await goto(resolve('/login'));
				return;
			}
			const message = showApiErrorToast(err, 'Failed to remove environment variable');
		} finally {
			deletingEnvVarName = null;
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

	const toggleReveal = (name: string) => {
		revealed = { ...revealed, [name]: !revealed[name] };
	};

	const buildUpdatePayload = () => {
		if (!app) return null;

		const payload: components['schemas']['UpdateAppDto'] = {};

		const trimmedBranch = branch.trim();
		if (trimmedBranch && trimmedBranch !== getBranch(app)) {
			payload.branch = trimmedBranch;
		}

		const trimmedRoot = rootDirectory.trim();
		if (trimmedRoot && trimmedRoot !== getRootDirectory(app)) {
			payload.rootDirectory = trimmedRoot;
		}

		if (app.appType === 'SERVER' || app.appType === 'DOCKER_IMAGE') {
			const portValue = port.trim() === '' ? null : Number(port);
			if (portValue !== null && Number.isNaN(portValue)) {
				updateError = 'Port must be a number';
				return null;
			}

			if (portValue !== null && portValue !== Number(getPort(app))) {
				payload.port = portValue;
			}
		}

		if (app.appType === 'SERVER') {
			const trimmedDockerfile = dockerfilePath.trim();
			if (trimmedDockerfile && trimmedDockerfile !== getDockerfilePath(app)) {
				payload.dockerfilePath = trimmedDockerfile;
			}
		}

		if (app.appType === 'STATIC') {
			const trimmedBuild = buildCommand.trim();
			if (trimmedBuild && trimmedBuild !== getBuildCommand(app)) {
				payload.buildCommand = trimmedBuild;
			}

			const trimmedOutDir = outDir.trim();
			if (trimmedOutDir && trimmedOutDir !== getOutputDir(app)) {
				payload.outDir = trimmedOutDir;
			}
		}

		if (app.appType === 'DOCKER_IMAGE') {
			const trimmedImageRef = imageRef.trim();
			if (trimmedImageRef && trimmedImageRef !== getImageRef(app)) {
				payload.imageRef = trimmedImageRef;
			}
		}

		return payload;
	};

	const onUpdate = async () => {
		updateError = null;
		const appId = page.params.id;

		if (!appId) return;

		const payload = buildUpdatePayload();
		if (!payload) return;
		if (Object.keys(payload).length === 0) {
			toast.message('No changes to update');
			return;
		}

		updating = true;
		try {
			await updateApp(api, appId, payload);
			await invalidateAll();
			toast.success('Application updated');
		} catch (err) {
			if (err instanceof ApiError && err.status === 401) {
				await goto(resolve('/login'));
				return;
			}
			showApiErrorToast(err, 'Failed to update app');
		} finally {
			updating = false;
		}
	};

	const onDelete = async () => {
		const appId = page.params.id;

		if (!appId) return;

		if (!canDelete) {
			toast.error('Type the app name to confirm deletion.');
			return;
		}

		deleting = true;
		try {
			await deleteApp(api, appId);
			toast.success('Application deleted');
			await goto(resolve('/apps'));
		} catch (err) {
			if (err instanceof ApiError && err.status === 401) {
				await goto(resolve('/login'));
				return;
			}
			showApiErrorToast(err, 'Failed to delete app');
		} finally {
			deleting = false;
		}
	};
</script>

<div class="mx-auto max-w-4xl space-y-6">
	<Card class="bg-card/70">
		<CardHeader>
			<CardTitle>App Configuration</CardTitle>
			<CardDescription>Update your app settings and deployment configuration.</CardDescription>
		</CardHeader>
		<CardContent class="space-y-6">
			{#if appType === 'SERVER' || appType === 'STATIC'}
				<div class="grid gap-4 md:grid-cols-2">
					<div class="space-y-2">
						<Label for="branch">Branch</Label>
						<Input id="branch" placeholder="main" bind:value={branch} disabled={updating} />
					</div>
					<div class="space-y-2">
						<Label for="root-directory">Root Directory</Label>
						<Input
							id="root-directory"
							placeholder="."
							bind:value={rootDirectory}
							disabled={updating}
						/>
					</div>
				</div>
			{/if}

			{#if appType === 'SERVER' || appType === 'DOCKER_IMAGE'}
				<div class="grid gap-4 md:grid-cols-2">
					<div class="space-y-2">
						<Label for="port">Port</Label>
						<Input
							id="port"
							type="text"
							inputmode="numeric"
							pattern="[0-9]*"
							placeholder="3000"
							bind:value={port}
							disabled={updating}
						/>
					</div>
					{#if appType === 'SERVER'}
						<div class="space-y-2">
							<Label for="dockerfile">Dockerfile Path</Label>
							<Input
								id="dockerfile"
								placeholder="Dockerfile"
								bind:value={dockerfilePath}
								disabled={updating}
							/>
						</div>
					{/if}
				</div>
			{:else if appType === 'STATIC'}
				<div class="grid gap-4 md:grid-cols-2">
					<div class="space-y-2">
						<Label for="build-command">Build Command</Label>
						<Input
							id="build-command"
							placeholder="npm run build"
							bind:value={buildCommand}
							disabled={updating}
						/>
					</div>
					<div class="space-y-2">
						<Label for="out-dir">Output Directory</Label>
						<Input id="out-dir" placeholder="dist" bind:value={outDir} disabled={updating} />
					</div>
				</div>
			{/if}

			{#if appType === 'DOCKER_IMAGE'}
				<div class="grid gap-4 md:grid-cols-2">
					<div class="space-y-2">
						<Label for="image-ref">Image Reference</Label>
						<Input
							id="image-ref"
							placeholder="nginx:latest"
							bind:value={imageRef}
							disabled={updating}
						/>
					</div>
				</div>
			{/if}

			{#if updateError}
				<p class="text-sm text-destructive">{updateError}</p>
			{/if}

			<div class="flex items-center justify-end">
				<Button onclick={onUpdate} disabled={updating}>
					{updating ? 'Saving...' : 'Save changes'}
				</Button>
			</div>
		</CardContent>
	</Card>
	<!-- Databases -->
	<Card class="bg-card/70">
		<CardHeader>
			<CardTitle>Databases</CardTitle>
			<CardDescription>Attach databases to this app and manage aliases.</CardDescription>
		</CardHeader>
		<CardContent class="space-y-4">
			{#if appDatabases.length === 0}
				<p class="text-sm text-muted-foreground">No databases connected yet.</p>
			{:else}
				<div class="overflow-hidden rounded-lg border border-border/60">
					<div
						class="grid grid-cols-[1fr_1fr_120px] gap-4 border-b border-border/60 bg-muted/40 px-4 py-2 text-xs font-semibold tracking-wide text-muted-foreground uppercase"
					>
						<span>Alias</span>
						<span>Database</span>
						<span class="text-right">Actions</span>
					</div>
					<div class="divide-y divide-border/60">
						{#each appDatabases as db (db.id)}
							<div class="grid grid-cols-[1fr_1fr_120px] gap-4 px-4 py-3">
								<div>
									<p class="text-sm font-medium text-foreground">{db.alias || '—'}</p>
								</div>
								<div class="text-sm text-muted-foreground">
									{db.dbName || '—'}
									{#if db.dbType}
										<span
											class="ml-2 rounded-full border border-border/60 bg-muted px-2 py-0.5 text-[10px] font-semibold"
										>
											{db.dbType}
										</span>
									{/if}
								</div>
								<div class="flex justify-end">
									<Button
										variant="ghost"
										size="icon-xs"
										onclick={() => db.id && onDisconnectDatabase(db.id)}
										disabled={disconnectingDbId === db.id || connectingDatabase}
										class="text-destructive hover:text-destructive"
									>
										<span class="sr-only">Disconnect</span>
										<Trash2 class="h-4 w-4" />
									</Button>
								</div>
							</div>
						{/each}
					</div>
				</div>
			{/if}

			<div class="space-y-3 border-t border-border/60 pt-4">
				<Label class="text-xs text-muted-foreground">Connect Database</Label>
				{#if availableDatabases.length === 0}
					<p class="text-sm text-muted-foreground">No available databases to connect.</p>
				{:else}
					<div class="grid gap-3 md:grid-cols-[1.2fr_1fr_auto]">
						<Root type="single" bind:value={selectedDatabaseId}>
							<SelectTrigger class="w-full">
								<span>
									{#if selectedDatabaseId}
										{@const selected = databases.find((db) => String(db.id) === selectedDatabaseId)}
										{selected?.dbName || 'Select database'}
									{:else}
										Select database
									{/if}
								</span>
							</SelectTrigger>
							<SelectContent class="max-h-64 w-(--bits-select-anchor-width) overflow-y-auto">
								{#each availableDatabases as db (db.id)}
									<SelectItem value={String(db.id)}>
										<div class="flex items-center gap-2">
											<span class="truncate">{db.dbName}</span>
											{#if db.dbType}
												<span class="text-[10px] text-muted-foreground">{db.dbType}</span>
											{/if}
										</div>
									</SelectItem>
								{/each}
							</SelectContent>
						</Root>
						<Input
							placeholder="Alias (e.g. MAIN_DB)"
							bind:value={newDatabaseAlias}
							disabled={connectingDatabase}
						/>
						<Button onclick={onConnectDatabase} disabled={connectingDatabase}>
							{connectingDatabase ? 'Connecting...' : 'Connect'}
						</Button>
					</div>
					{#if databaseError}
						<p class="text-sm text-destructive">{databaseError}</p>
					{/if}
				{/if}
			</div>
		</CardContent>
	</Card>
	<!-- Environment Variables -->
	<Card class="bg-card/70">
		<CardHeader>
			<CardTitle>Environment Variables</CardTitle>
			<CardDescription>Manage build and runtime environment settings.</CardDescription>
		</CardHeader>
		<CardContent class="space-y-4">
			{#if envVars.length === 0}
				<p class="text-sm text-muted-foreground">No environment variables configured.</p>
			{:else}
				<div class="overflow-hidden rounded-lg border border-border/60">
					<div
						class="grid grid-cols-[1.5fr_2fr_80px] gap-4 border-b border-border/60 bg-muted/40 px-4 py-2 text-xs font-semibold tracking-wide text-muted-foreground uppercase"
					>
						<span>Name</span>
						<span>Value</span>
						<span class="text-right">Actions</span>
					</div>
					<div class="divide-y divide-border/60">
						{#each envVars as envVar, i (envVar.name + i)}
							<div class="grid grid-cols-[1.5fr_2fr_80px] gap-4 px-4 py-3">
								<code class="text-sm font-medium text-foreground">{envVar.name}</code>
								<div class="flex items-center gap-2">
									<code class="text-sm text-muted-foreground">
										{#if revealed[envVar.name]}
											{envVar.value || '—'}
										{:else}
											••••••••
										{/if}
									</code>
									<Button
										variant="ghost"
										size="icon-xs"
										onclick={() => toggleReveal(envVar.name)}
										aria-label="Toggle value visibility"
									>
										{#if revealed[envVar.name]}
											<EyeOff class="h-3.5 w-3.5" />
										{:else}
											<Eye class="h-3.5 w-3.5" />
										{/if}
									</Button>
									<Button
										variant="ghost"
										size="icon-xs"
										onclick={() => copyToClipboard(envVar.value || '', envVar.name)}
										aria-label="Copy value"
									>
										{#if copiedKey === envVar.name}
											<Check class="h-3.5 w-3.5 text-primary" />
										{:else}
											<Copy class="h-3.5 w-3.5" />
										{/if}
									</Button>
								</div>
								<div class="flex justify-end">
									<Button
										variant="ghost"
										size="icon-xs"
										onclick={() => onDeleteEnvVar(envVar.name)}
										disabled={deletingEnvVarName === envVar.name || savingEnvVar || deleting}
										class="text-destructive hover:text-destructive"
									>
										<span class="sr-only">Delete</span>
										<Trash2 class="h-4 w-4" />
									</Button>
								</div>
							</div>
						{/each}
					</div>
				</div>
			{/if}

			<div class="space-y-3 border-t border-border/60 pt-4">
				<Label class="text-xs text-muted-foreground">Add New Variable</Label>
				<div class="grid gap-3 md:grid-cols-[1fr_1fr_auto]">
					<Input
						placeholder="VARIABLE_NAME"
						bind:value={newEnvVarName}
						disabled={savingEnvVar || deleting}
					/>
					<Input
						placeholder="Value"
						bind:value={newEnvVarValue}
						disabled={savingEnvVar || deleting}
					/>
					<Button onclick={onAddEnvVar} disabled={savingEnvVar || deleting}>
						{savingEnvVar ? 'Saving...' : 'Save'}
					</Button>
				</div>
			</div>
		</CardContent>
	</Card>

	<!-- Danger Zone -->
	<Card class="border-destructive/30 bg-card/70">
		<CardHeader>
			<CardTitle>Danger Zone</CardTitle>
			<CardDescription>
				Delete this application and all associated deployments and environment settings.
			</CardDescription>
		</CardHeader>
		<CardContent class="space-y-4">
			<div class="rounded-lg border border-destructive/30 bg-destructive/5 p-4 text-sm">
				<p class="font-medium text-destructive">This action is permanent.</p>
				<p class="text-muted-foreground">
					Type <span class="font-semibold text-foreground">{appName || 'the app name'}</span> to confirm
					deletion.
				</p>
			</div>

			<div class="space-y-2">
				<Label for="confirm-name" class="text-xs text-muted-foreground">Confirmation</Label>
				<Input
					id="confirm-name"
					placeholder="Type the app name"
					bind:value={confirmName}
					disabled={deleting}
				/>
			</div>

			<AlertDialog.Root>
				<AlertDialog.Trigger class="w-full">
					{#snippet child({ props })}
						<Button
							{...props}
							variant="destructive"
							class="w-full"
							disabled={!canDelete || deleting}
						>
							<Trash2 class="mr-2 h-4 w-4" />
							{deleting ? 'Deleting...' : 'Delete Application'}
						</Button>
					{/snippet}
				</AlertDialog.Trigger>
				<AlertDialog.Content>
					<AlertDialog.Header>
						<AlertDialog.Title>Delete {appName || 'application'}?</AlertDialog.Title>
						<AlertDialog.Description>
							This will permanently remove the application and all related resources. This action
							cannot be undone.
						</AlertDialog.Description>
					</AlertDialog.Header>
					<AlertDialog.Footer>
						<AlertDialog.Cancel disabled={deleting}>Cancel</AlertDialog.Cancel>
						<AlertDialog.Action
							variant="destructive"
							disabled={!canDelete || deleting}
							onclick={onDelete}
						>
							{deleting ? 'Deleting...' : 'Confirm Delete'}
						</AlertDialog.Action>
					</AlertDialog.Footer>
				</AlertDialog.Content>
			</AlertDialog.Root>
		</CardContent>
	</Card>
</div>
