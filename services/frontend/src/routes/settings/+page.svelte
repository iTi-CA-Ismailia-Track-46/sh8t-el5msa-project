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
	import { removeInstallationFromUser } from '$lib/api/github';
	import { toast } from 'svelte-sonner';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';

	let removing = $state(false);

	const onRemoveGitHubInstallation = async () => {
		const token = getAccessToken();
		if (!token) {
			await goto(resolve('/login'));
			return;
		}

		removing = true;
		try {
			await removeInstallationFromUser(token);
			toast.success('GitHub installation removed');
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
			<p class="text-sm text-muted-foreground">
				Disconnect the GitHub App installation from your account. This will remove access to your
				repositories.
			</p>
			<div class="mt-4">
				<AlertDialog.Root>
					<AlertDialog.Trigger class="w-full">
						{#snippet child({ props })}
							<Button {...props} variant="destructive" class="w-full" disabled={removing}>
								{removing ? 'Removing...' : 'Remove GitHub Installation'}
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
								{removing ? 'Removing...' : 'Confirm Remove'}
							</AlertDialog.Action>
						</AlertDialog.Footer>
					</AlertDialog.Content>
				</AlertDialog.Root>
			</div>
		</CardContent>
	</Card>
</div>
