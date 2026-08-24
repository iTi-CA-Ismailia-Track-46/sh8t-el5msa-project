<script lang="ts">
	import { workspace } from '$lib/stores/workspace.svelte';
	import { createOrganization } from '$lib/api/organizations';
	import * as DropdownMenu from '$lib/components/ui/dropdown-menu';
	import * as Dialog from '$lib/components/ui/dialog';
	import { Button } from '$lib/components/ui/button';
	import { Input } from '$lib/components/ui/input';
	import { Label } from '$lib/components/ui/label';
	import { toast } from 'svelte-sonner';
	import { ChevronsUpDown, Check, Plus, User, Users, Settings } from 'lucide-svelte';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';

	let createDialogOpen = $state(false);
	let newOrgName = $state('');
	let isCreating = $state(false);

	const handleCreateOrg = async (e: SubmitEvent) => {
		e.preventDefault();
		if (!newOrgName.trim()) return;

		isCreating = true;
		try {
			const org = await createOrganization(newOrgName.trim());
			toast.success(`Team "${org.name}" created successfully`);
			newOrgName = '';
			createDialogOpen = false;
			await workspace.loadOrganizations();
			workspace.setWorkspace(org.id);
			goto(resolve('/apps'));
		} catch (err: unknown) {
			const msg = err instanceof Error ? err.message : 'Failed to create team';
			toast.error(msg);
		} finally {
			isCreating = false;
		}
	};

	const selectWorkspace = (orgId: number | null) => {
		workspace.setWorkspace(orgId);
		goto(resolve('/apps'));
	};
</script>

<div class="px-2 py-2">
	<DropdownMenu.Root>
		<DropdownMenu.Trigger>
			{#snippet child({ props })}
				<button
					{...props}
					class="flex w-full items-center justify-between gap-2 rounded-lg border border-border/60 bg-sidebar-accent/50 px-3 py-2 text-left text-xs font-medium text-sidebar-foreground transition-colors hover:bg-sidebar-accent"
				>
					<div class="flex items-center gap-2 truncate">
						{#if workspace.isPersonal}
							<div
								class="flex h-5 w-5 shrink-0 items-center justify-center rounded bg-zinc-800 text-zinc-300"
							>
								<User class="h-3 w-3" />
							</div>
							<span class="truncate font-semibold">Personal Workspace</span>
						{:else}
							<div
								class="flex h-5 w-5 shrink-0 items-center justify-center rounded bg-primary/20 text-primary"
							>
								<Users class="h-3 w-3" />
							</div>
							<span class="truncate font-semibold">{workspace.currentOrg?.name ?? 'Team'}</span>
						{/if}
					</div>
					<ChevronsUpDown class="h-3.5 w-3.5 shrink-0 text-muted-foreground" />
				</button>
			{/snippet}
		</DropdownMenu.Trigger>
		<DropdownMenu.Content align="start" class="w-56 border-border">
			<DropdownMenu.Label class="text-[10px] tracking-wider text-muted-foreground uppercase">
				Workspaces
			</DropdownMenu.Label>

			<!-- Personal Workspace -->
			<DropdownMenu.Item onSelect={() => selectWorkspace(null)} class="cursor-pointer gap-2 py-2">
				<User class="h-4 w-4 text-muted-foreground" />
				<span class="flex-1">Personal</span>
				{#if workspace.isPersonal}
					<Check class="h-3.5 w-3.5 text-primary" />
				{/if}
			</DropdownMenu.Item>

			{#if workspace.organizations.length > 0}
				<DropdownMenu.Separator />
				<DropdownMenu.Label class="text-[10px] tracking-wider text-muted-foreground uppercase">
					Teams
				</DropdownMenu.Label>

				{#each workspace.organizations as org (org.id)}
					<DropdownMenu.Item
						onSelect={() => selectWorkspace(org.id)}
						class="cursor-pointer gap-2 py-2"
					>
						<Users class="h-4 w-4 text-muted-foreground" />
						<span class="flex-1 truncate">{org.name}</span>
						{#if workspace.activeOrgId === org.id}
							<Check class="h-3.5 w-3.5 text-primary" />
						{/if}
					</DropdownMenu.Item>
				{/each}
			{/if}

			<DropdownMenu.Separator />

			<!-- Create New Team Button -->
			<DropdownMenu.Item
				onSelect={() => {
					createDialogOpen = true;
				}}
				class="cursor-pointer gap-2 py-2 text-primary focus:text-primary"
			>
				<Plus class="h-4 w-4" />
				<span>Create Team</span>
			</DropdownMenu.Item>

			{#if !workspace.isPersonal && workspace.activeOrgId}
				<DropdownMenu.Item
					onSelect={() =>
						goto(resolve('/teams/[id]', { id: String(workspace.activeOrgId) }))}
					class="cursor-pointer gap-2 py-2"
				>
					<Settings class="h-4 w-4 text-muted-foreground" />
					<span>Team Settings</span>
				</DropdownMenu.Item>
			{/if}
		</DropdownMenu.Content>
	</DropdownMenu.Root>
</div>

<!-- Create Team Modal Dialog -->
<Dialog.Root bind:open={createDialogOpen}>
	<Dialog.Content class="sm:max-w-md">
		<form onsubmit={handleCreateOrg}>
			<Dialog.Header>
				<Dialog.Title>Create New Team</Dialog.Title>
				<Dialog.Description>
					Collaborate with teammates on shared apps, databases, and deployment pipelines.
				</Dialog.Description>
			</Dialog.Header>
			<div class="space-y-4 py-4">
				<div class="space-y-2">
					<Label for="team-name">Team Name</Label>
					<Input
						id="team-name"
						placeholder="e.g. Graduation Project, OS Track #1"
						bind:value={newOrgName}
						required
						minlength={2}
						maxlength={50}
						disabled={isCreating}
					/>
				</div>
			</div>
			<Dialog.Footer>
				<Button
					type="button"
					variant="outline"
					onclick={() => {
						createDialogOpen = false;
					}}
					disabled={isCreating}
				>
					Cancel
				</Button>
				<Button type="submit" disabled={isCreating || !newOrgName.trim()}>
					{isCreating ? 'Creating...' : 'Create Team'}
				</Button>
			</Dialog.Footer>
		</form>
	</Dialog.Content>
</Dialog.Root>
