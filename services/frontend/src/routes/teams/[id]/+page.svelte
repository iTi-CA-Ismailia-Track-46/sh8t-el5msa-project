<script lang="ts">
	import { page } from '$app/state';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { workspace } from '$lib/stores/workspace.svelte';
	import {
		getOrganization,
		addOrganizationMember,
		removeOrganizationMember,
		deleteOrganization,
		updateOrganizationMemberRole,
		type Organization,
		type OrganizationMember
	} from '$lib/api/organizations';
	import { Button } from '$lib/components/ui/button';
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Badge } from '$lib/components/ui/badge';
	import * as Dialog from '$lib/components/ui/dialog';
	import * as AlertDialog from '$lib/components/ui/alert-dialog';
	import { Input } from '$lib/components/ui/input';
	import { Label } from '$lib/components/ui/label';
	import { getRelativeTime } from '$lib/utils/time';
	import { toast } from 'svelte-sonner';
	import {
		Users,
		UserPlus,
		ShieldCheck,
		UserCheck,
		ArrowLeft,
		Trash2,
		CheckCircle2,
		AlertTriangle,
		User
	} from 'lucide-svelte';

	const teamId = $derived(parseInt(page.params.id ?? '0'));

	let org = $state<Organization | null>(null);
	let loading = $state(true);

	let addMemberOpen = $state(false);
	let newMemberUsername = $state('');
	let isAddingMember = $state(false);

	let memberToRemove = $state<OrganizationMember | null>(null);
	let isRemovingMember = $state(false);

	let deleteTeamOpen = $state(false);
	let isDeletingTeam = $state(false);

	const loadOrgDetails = async () => {
		if (isNaN(teamId) || teamId <= 0) return;
		loading = true;
		try {
			org = await getOrganization(teamId);
		} catch {
			toast.error('Failed to load team details');
			goto(resolve('/teams'));
		} finally {
			loading = false;
		}
	};

	$effect(() => {
		loadOrgDetails();
	});

	const handleAddMember = async (e: SubmitEvent) => {
		e.preventDefault();
		if (!newMemberUsername.trim() || !org) return;

		isAddingMember = true;
		try {
			await addOrganizationMember(org.id, newMemberUsername.trim());
			toast.success(`User "${newMemberUsername}" added to team`);
			newMemberUsername = '';
			addMemberOpen = false;
			await loadOrgDetails();
			await workspace.loadOrganizations();
		} catch (err: unknown) {
			const msg = err instanceof Error ? err.message : 'Failed to add member';
			toast.error(msg);
		} finally {
			isAddingMember = false;
		}
	};

	const handleRemoveMember = async () => {
		if (!memberToRemove || !org) return;

		isRemovingMember = true;
		try {
			await removeOrganizationMember(org.id, memberToRemove.userId);
			toast.success(`Member "${memberToRemove.username}" removed`);
			memberToRemove = null;
			await loadOrgDetails();
			await workspace.loadOrganizations();
		} catch (err: unknown) {
			const msg = err instanceof Error ? err.message : 'Failed to remove member';
			toast.error(msg);
		} finally {
			isRemovingMember = false;
		}
	};

	const handleToggleAdmin = async (member: OrganizationMember) => {
		if (!org) return;
		const newAdminStatus = !member.admin;
		try {
			await updateOrganizationMemberRole(org.id, member.userId, newAdminStatus);
			toast.success(
				newAdminStatus
					? `Promoted "${member.username}" to Admin`
					: `Demoted "${member.username}" to Member`
			);
			await loadOrgDetails();
			await workspace.loadOrganizations();
		} catch (err: unknown) {
			const msg = err instanceof Error ? err.message : 'Failed to update member role';
			toast.error(msg);
		}
	};

	const handleDeleteTeam = async () => {
		if (!org) return;

		isDeletingTeam = true;
		try {
			await deleteOrganization(org.id);
			toast.success(`Team "${org.name}" deleted successfully`);
			deleteTeamOpen = false;
			if (workspace.activeOrgId === org.id) {
				workspace.setWorkspace(null);
			}
			await workspace.loadOrganizations();
			goto(resolve('/teams'));
		} catch (err: unknown) {
			const msg = err instanceof Error ? err.message : 'Failed to delete team';
			toast.error(msg);
		} finally {
			isDeletingTeam = false;
		}
	};

	const switchActiveWorkspace = () => {
		if (!org) return;
		workspace.setWorkspace(org.id);
		toast.success(`Switched active workspace to "${org.name}"`);
		goto(resolve('/apps'));
	};
</script>

<div class="space-y-6">
	<!-- Back link & Actions -->
	<div class="flex items-center justify-between">
		<a
			href={resolve('/teams')}
			class="inline-flex items-center gap-2 text-sm font-medium text-muted-foreground transition-colors hover:text-foreground"
		>
			<ArrowLeft class="h-4 w-4" />
			<span>Back to Teams</span>
		</a>
	</div>

	{#if loading || !org}
		<Card class="border-border/40 p-8">
			<div class="flex items-center gap-4">
				<div class="h-12 w-12 animate-pulse rounded-lg bg-muted"></div>
				<div class="space-y-2">
					<div class="h-6 w-48 animate-pulse rounded bg-muted"></div>
					<div class="h-4 w-32 animate-pulse rounded bg-muted"></div>
				</div>
			</div>
		</Card>
	{:else}
		<!-- Main Team Banner -->
		<Card class="border-border/60 bg-card/60 backdrop-blur-sm">
			<CardHeader class="p-6">
				<div class="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
					<div class="flex items-center gap-4">
						<div
							class="flex h-14 w-14 items-center justify-center rounded-xl border border-primary/20 bg-primary/10 text-primary"
						>
							<Users class="h-7 w-7" />
						</div>
						<div>
							<div class="flex items-center gap-2.5">
								<CardTitle class="text-2xl font-bold tracking-tight">{org.name}</CardTitle>
								{#if org.isAdmin}
									<Badge
										variant="outline"
										class="gap-1 border-primary/40 bg-primary/5 text-xs text-primary"
									>
										<ShieldCheck class="h-3.5 w-3.5" />
										Admin
									</Badge>
								{:else}
									<Badge
										variant="outline"
										class="gap-1 border-zinc-700 bg-zinc-800/40 text-xs text-zinc-300"
									>
										<UserCheck class="h-3.5 w-3.5" />
										Member
									</Badge>
								{/if}
							</div>
							<CardDescription class="mt-1 text-xs">
								Created by <strong class="text-foreground">{org.createdByUsername}</strong> • {getRelativeTime(
									org.createdAt
								)}
							</CardDescription>
						</div>
					</div>

					<div class="flex items-center gap-2">
						{#if workspace.activeOrgId === org.id}
							<Badge
								variant="secondary"
								class="gap-1.5 border-primary/30 bg-primary/10 px-3 py-1.5 text-xs font-semibold text-primary"
							>
								<CheckCircle2 class="h-3.5 w-3.5" />
								Active Workspace
							</Badge>
						{:else}
							<Button variant="outline" size="sm" onclick={switchActiveWorkspace}>
								Set as Active Workspace
							</Button>
						{/if}
					</div>
				</div>
			</CardHeader>
		</Card>

		<!-- 2-Column Responsive Layout -->
		<div class="grid gap-6 lg:grid-cols-3">
			<!-- Left / Main Column: Team Members -->
			<div class="space-y-6 lg:col-span-2">
				<Card class="border-border/60 bg-card/60">
					<CardHeader class="p-6">
						<div class="flex items-center justify-between">
							<div>
								<CardTitle class="text-lg font-semibold"
									>Team Members ({org.members.length})</CardTitle
								>
								<CardDescription class="text-xs">
									Collaborators with shared access to applications and databases.
								</CardDescription>
							</div>
							{#if org.isAdmin}
								<Button
									size="sm"
									class="gap-1.5"
									onclick={() => {
										addMemberOpen = true;
									}}
								>
									<UserPlus class="h-4 w-4" />
									Add Member
								</Button>
							{/if}
						</div>
					</CardHeader>
					<CardContent class="p-6 pt-0">
						<div
							class="divide-y divide-border/40 rounded-lg border border-border/40 bg-background/50"
						>
							{#each org.members as member (member.id)}
								<div
									class="flex items-center justify-between p-4 transition-colors hover:bg-muted/30"
								>
									<div class="flex items-center gap-3.5">
										{#if member.githubAvatarUrl}
											<img
												src={member.githubAvatarUrl}
												alt={member.username}
												class="h-9 w-9 rounded-full border border-border/60"
											/>
										{:else}
											<div
												class="flex h-9 w-9 items-center justify-center rounded-full border border-border/60 bg-zinc-800 text-xs font-bold text-zinc-200"
											>
												{member.username.slice(0, 2).toUpperCase()}
											</div>
										{/if}
										<div>
											<div class="flex items-center gap-2">
												<span class="text-sm font-semibold text-foreground">{member.username}</span>
												{#if member.githubUsername}
													<span class="text-xs text-muted-foreground">@{member.githubUsername}</span
													>
												{/if}
											</div>
											<p class="text-[11px] text-muted-foreground">
												Joined {getRelativeTime(member.joinedAt)}
											</p>
										</div>
									</div>

									<div class="flex items-center gap-3">
										{#if member.admin}
											<Badge
												variant="outline"
												class="border-primary/40 bg-primary/5 text-[11px] text-primary"
											>
												Admin
											</Badge>
										{:else}
											<Badge
												variant="outline"
												class="border-zinc-700 bg-zinc-800/40 text-[11px] text-zinc-300"
											>
												Member
											</Badge>
										{/if}

										{#if org.isAdmin && member.userId !== org.createdByUserId}
											<Button
												variant="outline"
												size="sm"
												class="h-7 gap-1 px-2 text-[11px]"
												onclick={() => handleToggleAdmin(member)}
											>
												{#if member.admin}
													Demote to Member
												{:else}
													<ShieldCheck class="h-3 w-3 text-primary" />
													Make Admin
												{/if}
											</Button>
											<Button
												variant="ghost"
												size="icon"
												class="h-7 w-7 text-muted-foreground hover:bg-destructive/10 hover:text-destructive"
												onclick={() => {
													memberToRemove = member;
												}}
											>
												<Trash2 class="h-3.5 w-3.5" />
											</Button>
										{/if}
									</div>
								</div>
							{/each}
						</div>
					</CardContent>
				</Card>
			</div>

			<!-- Right Column: Sidebar Stats & Danger Zone -->
			<div class="space-y-6">
				<!-- Quick Info Card -->
				<Card class="border-border/60 bg-card/60">
					<CardHeader class="p-5 pb-3">
						<CardTitle class="text-sm font-semibold">Workspace Info</CardTitle>
					</CardHeader>
					<CardContent class="space-y-3 p-5 pt-0 text-xs text-muted-foreground">
						<div class="flex justify-between border-b border-border/30 py-1">
							<span>Created By</span>
							<strong class="text-foreground">{org.createdByUsername}</strong>
						</div>
						<div class="flex justify-between border-b border-border/30 py-1">
							<span>Total Members</span>
							<strong class="text-foreground">{org.members.length}</strong>
						</div>
						<div class="flex justify-between py-1">
							<span>Your Role</span>
							<strong class="text-foreground">{org.isAdmin ? 'Admin' : 'Member'}</strong>
						</div>
					</CardContent>
				</Card>

				<!-- Danger Zone (Admin Only) -->
				{#if org.isAdmin}
					<Card class="border-destructive/30 bg-destructive/5">
						<CardHeader class="p-5 pb-3">
							<div class="flex items-center gap-2 text-destructive">
								<AlertTriangle class="h-4 w-4" />
								<CardTitle class="text-sm font-semibold">Danger Zone</CardTitle>
							</div>
						</CardHeader>
						<CardContent class="space-y-3 p-5 pt-0">
							<p class="text-xs text-muted-foreground">
								Deleting the team will revoke access for all members.
							</p>
							<Button
								variant="destructive"
								size="sm"
								class="w-full"
								onclick={() => {
									deleteTeamOpen = true;
								}}
							>
								Delete Team
							</Button>
						</CardContent>
					</Card>
				{/if}
			</div>
		</div>
	{/if}
</div>

<!-- Add Member Modal Dialog -->
<Dialog.Root bind:open={addMemberOpen}>
	<Dialog.Content class="sm:max-w-md">
		<form onsubmit={handleAddMember}>
			<Dialog.Header>
				<Dialog.Title>Add Team Member</Dialog.Title>
				<Dialog.Description>
					Enter the username of a registered platform user to invite them to this team.
				</Dialog.Description>
			</Dialog.Header>
			<div class="space-y-4 py-4">
				<div class="space-y-2">
					<Label for="username">Username</Label>
					<Input
						id="username"
						placeholder="e.g. johndoe"
						bind:value={newMemberUsername}
						required
						disabled={isAddingMember}
					/>
				</div>
			</div>
			<Dialog.Footer>
				<Button
					type="button"
					variant="outline"
					onclick={() => {
						addMemberOpen = false;
					}}
					disabled={isAddingMember}
				>
					Cancel
				</Button>
				<Button type="submit" disabled={isAddingMember || !newMemberUsername.trim()}>
					{isAddingMember ? 'Adding...' : 'Add Member'}
				</Button>
			</Dialog.Footer>
		</form>
	</Dialog.Content>
</Dialog.Root>

<!-- Remove Member Confirmation Dialog -->
<AlertDialog.Root
	open={Boolean(memberToRemove)}
	onOpenChange={(open) => {
		if (!open) memberToRemove = null;
	}}
>
	<AlertDialog.Content>
		<AlertDialog.Header>
			<AlertDialog.Title>Remove Team Member?</AlertDialog.Title>
			<AlertDialog.Description>
				Are you sure you want to remove <strong>{memberToRemove?.username}</strong> from this team? They
				will lose access to all team apps and databases.
			</AlertDialog.Description>
		</AlertDialog.Header>
		<AlertDialog.Footer>
			<AlertDialog.Cancel disabled={isRemovingMember}>Cancel</AlertDialog.Cancel>
			<AlertDialog.Action
				variant="destructive"
				disabled={isRemovingMember}
				onclick={handleRemoveMember}
			>
				{isRemovingMember ? 'Removing...' : 'Confirm Remove'}
			</AlertDialog.Action>
		</AlertDialog.Footer>
	</AlertDialog.Content>
</AlertDialog.Root>

<!-- Delete Team Confirmation Dialog -->
<AlertDialog.Root bind:open={deleteTeamOpen}>
	<AlertDialog.Content>
		<AlertDialog.Header>
			<AlertDialog.Title>Delete Team?</AlertDialog.Title>
			<AlertDialog.Description>
				Are you sure you want to permanently delete the team <strong>{org?.name}</strong>? This
				action cannot be undone.
			</AlertDialog.Description>
		</AlertDialog.Header>
		<AlertDialog.Footer>
			<AlertDialog.Cancel disabled={isDeletingTeam}>Cancel</AlertDialog.Cancel>
			<AlertDialog.Action
				variant="destructive"
				disabled={isDeletingTeam}
				onclick={handleDeleteTeam}
			>
				{isDeletingTeam ? 'Deleting...' : 'Confirm Delete'}
			</AlertDialog.Action>
		</AlertDialog.Footer>
	</AlertDialog.Content>
</AlertDialog.Root>
