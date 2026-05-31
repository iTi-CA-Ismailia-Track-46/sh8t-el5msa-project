<script lang="ts">
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Button } from '$lib/components/ui/button';
	import * as AlertDialog from '$lib/components/ui/alert-dialog';
	import { getAccessToken } from '$lib/auth/token';
	import {
		getInstallation,
		getRepositories,
		removeInstallationFromUser,
		type GetInstallationDto
	} from '$lib/api/github';
	import { ApiError } from '$lib/api/error';
	import type { ApiProblemDetail } from '$lib/types/api';
	import { toast } from 'svelte-sonner';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { onMount } from 'svelte';
	import { AlertCircle, Plus, ExternalLink } from 'lucide-svelte';

	let removing = $state(false);
	let loading = $state(true);
	let installation = $state<GetInstallationDto | null>(null);
	let installationUrl = $state<string | null>(null);

	const loadInstallationUrl = async (token: string) => {
		installationUrl = null;
		try {
			// We only use this call to discover installationUrl when GitHub isn't connected.
			await getRepositories(token);
		} catch (err) {
			if (err instanceof ApiError) {
				const detail = err.detail as ApiProblemDetail;
				if (detail && detail.installationUrl) installationUrl = detail.installationUrl;
			}
		}
	};

	const loadInstallation = async () => {
		const token = getAccessToken();
		if (!token) {
			loading = false;
			return;
		}

		loading = true;
		try {
			installation = await getInstallation(token);
			if (!installation?.installationId) {
				await loadInstallationUrl(token);
			}
		} catch (err) {
			console.error('Failed to load GitHub installation', err);
			toast.error('Failed to load GitHub connection details. Please try again later.');
		} finally {
			loading = false;
		}
	};

	onMount(() => {
		loadInstallation();
	});

	const onRemoveGitHubInstallation = async () => {
		const token = getAccessToken();
		if (!token) {
			await goto(resolve('/login'));
			return;
		}

		const installedId = installation?.installationId;

		removing = true;
		try {
			await removeInstallationFromUser(token);
			toast.success('GitHub installation removed');
			installation = null;
			await loadInstallationUrl(token);

			const url = installedId
				? `https://github.com/settings/installations/${String(installedId)}`
				: 'https://github.com/settings/installations';
			window.open(url, '_blank', 'noopener');
		} catch (err) {
			const message = err instanceof Error ? err.message : 'Failed to remove GitHub installation';
			toast.error(message);
		} finally {
			removing = false;
		}
	};
</script>

<div class="mx-auto max-w-4xl space-y-4">
	<Card class="bg-card/70">
		<CardHeader>
			<CardTitle>Global Settings</CardTitle>
			<CardDescription>Account-wide preferences and system configuration.</CardDescription>
		</CardHeader>
		<CardContent class="text-sm text-muted-foreground">Settings will appear here soon.</CardContent>
	</Card>

	<Card class="bg-card/70">
		<CardHeader>
			<CardTitle>GitHub Integration</CardTitle>
			<CardDescription>Manage your GitHub App installation for this account.</CardDescription>
		</CardHeader>
		<CardContent>
			{#if loading}
				<p class="text-sm text-muted-foreground">Loading GitHub connection…</p>
			{:else if !installation?.installationId}
				{#if installationUrl}
					<div class="mb-4 rounded-lg border border-primary/50 bg-primary/10 p-4 backdrop-blur-sm">
						<div class="flex items-start gap-3">
							<AlertCircle class="mt-0.5 h-5 w-5 text-primary" />
							<div class="flex-1">
								<h4 class="font-semibold text-primary">GitHub App Installation Required</h4>
								<p class="mt-1 text-sm text-muted-foreground">
									To deploy from GitHub repositories, you need to install or authorize our GitHub
									App for your account or organization.
								</p>
								<div class="mt-4 flex gap-3">
									<Button href={installationUrl} class="h-9 gap-2">
										Install GitHub App
										<Plus class="h-4 w-4" />
									</Button>
								</div>
							</div>
						</div>
					</div>
				{:else}
					<p class="text-sm text-muted-foreground">No GitHub installation connected.</p>
					<div class="mt-4">
						<Button
							href="https://github.com/settings/installations"
							variant="outline"
							class="gap-2"
						>
							Manage installations on GitHub
							<ExternalLink class="h-4 w-4" />
						</Button>
					</div>
				{/if}
			{:else}
				<div class="mb-4 flex items-center justify-between gap-4">
					<div class="flex items-center gap-3">
						{#if installation.avatarUrl}
							<img
								src={installation.avatarUrl}
								alt={installation.username ?? 'GitHub user'}
								class="h-8 w-8 rounded-full"
							/>
						{/if}
						<div>
							<div class="font-medium">{installation.username ?? 'Connected'}</div>
							<a
								class="inline-flex items-center gap-1 text-sm text-muted-foreground hover:underline"
								href={`https://github.com/settings/installations/${String(installation.installationId)}`}
								target="_blank"
								rel="noopener noreferrer"
							>
								Manage on GitHub
								<ExternalLink class="h-3.5 w-3.5" />
							</a>
						</div>
					</div>
				</div>

				<AlertDialog.Root>
					<AlertDialog.Trigger class="w-full">
						{#snippet child({ props })}
							<Button {...props} variant="destructive" class="w-full" disabled={removing}>
								{removing ? 'Removing…' : 'Remove GitHub Installation'}
							</Button>
						{/snippet}
					</AlertDialog.Trigger>
					<AlertDialog.Content>
						<AlertDialog.Header>
							<AlertDialog.Title>Remove GitHub installation?</AlertDialog.Title>
							<AlertDialog.Description>
								This will disconnect your account from the GitHub App and revoke repository access.
							</AlertDialog.Description>
						</AlertDialog.Header>
						<AlertDialog.Footer>
							<AlertDialog.Cancel disabled={removing}>Cancel</AlertDialog.Cancel>
							<AlertDialog.Action
								variant="destructive"
								disabled={removing}
								onclick={onRemoveGitHubInstallation}
							>
								{removing ? 'Removing…' : 'Confirm Remove'}
							</AlertDialog.Action>
						</AlertDialog.Footer>
					</AlertDialog.Content>
				</AlertDialog.Root>
			{/if}
		</CardContent>
	</Card>
</div>
