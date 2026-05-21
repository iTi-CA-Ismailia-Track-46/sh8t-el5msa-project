<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { page } from '$app/state';
	import { deleteApp, deleteAppEnvVar, getAppEnvVars, setAppEnvVar } from '$lib/api/apps';
	import { ApiError } from '$lib/api/error';
	import { getAccessToken } from '$lib/auth/token';
	import { getAppContext } from '$lib/contexts/app-context';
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
	import { Skeleton } from '$lib/components/ui/skeleton';
	import { toast } from 'svelte-sonner';
	import { Check, Copy, Eye, EyeOff, Trash2 } from 'lucide-svelte';
	import { writable } from 'svelte/store';
	import type { components } from '$lib/types/generated';

	const appContext = getAppContext();
	const detailsStore = appContext?.details ?? writable(null);

	let envVars = $state<components['schemas']['EnvVarDto'][]>([]);
	let envLoading = $state(true);
	let savingEnvVar = $state(false);
	let deletingEnvVarName = $state<string | null>(null);
	let newEnvVarName = $state('');
	let newEnvVarValue = $state('');
	let copiedKey = $state<string | null>(null);
	let revealed = $state<Record<string, boolean>>({});

	let confirmName = $state('');
	let deleting = $state(false);

	const appName = $derived($detailsStore?.app.appName || '');
	const canDelete = $derived(appName.length > 0 && confirmName === appName);

	const loadEnvVars = async () => {
		const token = getAccessToken();
		const appId = page.params.id;
		if (!token || !appId) return;

		envLoading = true;
		try {
			envVars = await getAppEnvVars(token, appId);
		} catch (err) {
			const message = err instanceof Error ? err.message : 'Failed to load environment variables';
			toast.error(message);
		} finally {
			envLoading = false;
		}
	};

	const onAddEnvVar = async () => {
		const token = getAccessToken();
		const appId = page.params.id;
		const name = newEnvVarName.trim();
		if (!token || !appId) return;
		if (!name) {
			toast.error('Environment variable name is required');
			return;
		}

		savingEnvVar = true;
		try {
			await setAppEnvVar(token, appId, {
				name,
				value: newEnvVarValue
			});
			newEnvVarName = '';
			newEnvVarValue = '';
			await loadEnvVars();
			toast.success('Environment variable saved');
		} catch (err) {
			const message = err instanceof ApiError ? err.message : 'Failed to save environment variable';
			toast.error(message);
		} finally {
			savingEnvVar = false;
		}
	};

	const onDeleteEnvVar = async (name: string) => {
		const token = getAccessToken();
		const appId = page.params.id;
		if (!token || !appId) return;

		deletingEnvVarName = name;
		try {
			await deleteAppEnvVar(token, appId, name);
			await loadEnvVars();
			toast.success('Environment variable removed');
		} catch (err) {
			const message =
				err instanceof ApiError ? err.message : 'Failed to remove environment variable';
			toast.error(message);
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
			const message = err instanceof Error ? err.message : 'Failed to copy';
			toast.error(message);
		}
	};

	const toggleReveal = (name: string) => {
		revealed = { ...revealed, [name]: !revealed[name] };
	};

	const onDelete = async () => {
		const token = getAccessToken();
		const appId = page.params.id;

		if (!token) {
			await goto(resolve('/login'));
			return;
		}

		if (!appId) return;

		if (!canDelete) {
			toast.error('Type the app name to confirm deletion.');
			return;
		}

		deleting = true;
		try {
			await deleteApp(token, appId);
			toast.success('Application deleted');
			await goto(resolve('/apps'));
		} catch (err) {
			const message = err instanceof ApiError ? err.message : 'Failed to delete app';
			toast.error(message);
		} finally {
			deleting = false;
		}
	};

	onMount(() => {
		loadEnvVars();
	});
</script>

<div class="mx-auto max-w-4xl space-y-6">
	<!-- Environment Variables -->
	<Card class="bg-card/70">
		<CardHeader>
			<CardTitle>Environment Variables</CardTitle>
			<CardDescription>Manage build and runtime environment settings.</CardDescription>
		</CardHeader>
		<CardContent class="space-y-4">
			{#if envLoading}
				<div class="space-y-2">
					{#each Array.from({ length: 3 }) as _, i (i)}
						<Skeleton class="h-10 w-full" />
					{/each}
				</div>
			{:else if envVars.length === 0}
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
						{#each envVars as envVar (envVar.name)}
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
