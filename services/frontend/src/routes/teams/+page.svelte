<script lang="ts">
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { workspace } from '$lib/stores/workspace.svelte';
	import {
		createOrganization,
		getOrganizations,
		type OrganizationListItem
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
	import { Input } from '$lib/components/ui/input';
	import { Label } from '$lib/components/ui/label';
	import { getRelativeTime } from '$lib/utils/time';
	import { toast } from 'svelte-sonner';
	import { Users, Plus, User, ArrowRight, ShieldCheck, UserCheck } from 'lucide-svelte';

	let createDialogOpen = $state(false);
	let newTeamName = $state('');
	let isCreating = $state(false);

	let teams = $state<OrganizationListItem[]>([]);
	let loading = $state(true);

	const loadTeams = async () => {
		loading = true;
		try {
			teams = await getOrganizations();
			await workspace.loadOrganizations();
		} catch {
			teams = [];
		} finally {
			loading = false;
		}
	};

	$effect(() => {
		loadTeams();
	});

	const handleCreateTeam = async (e: SubmitEvent) => {
		e.preventDefault();
		if (!newTeamName.trim()) return;

		isCreating = true;
		try {
			const org = await createOrganization(newTeamName.trim());
			toast.success(`Team "${org.name}" created successfully`);
			newTeamName = '';
			createDialogOpen = false;
			await loadTeams();
			workspace.setWorkspace(org.id);
			goto(resolve('/teams/[id]', { id: String(org.id) }));
		} catch (err: unknown) {
			const msg = err instanceof Error ? err.message : 'Failed to create team';
			toast.error(msg);
		} finally {
			isCreating = false;
		}
	};

	const switchToWorkspace = (orgId: number | null) => {
		workspace.setWorkspace(orgId);
		toast.success(orgId ? 'Switched to Team workspace' : 'Switched to Personal workspace');
		goto(resolve('/apps'));
	};
</script>

<div class="space-y-6">
	<!-- Page Header -->
	<div class="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
		<div>
			<h1 class="text-2xl font-bold tracking-tight text-foreground">Teams & Organizations</h1>
			<p class="text-sm text-muted-foreground">
				Collaborate with teammates on shared deployments, databases, and environments.
			</p>
		</div>
		<Button
			onclick={() => {
				createDialogOpen = true;
			}}
			class="gap-2"
		>
			<Plus class="h-4 w-4" />
			Create Team
		</Button>
	</div>

	<!-- Personal Workspace Card -->
	<Card class="border-border/60 bg-card/60 backdrop-blur-sm">
		<CardHeader class="pb-3">
			<div class="flex items-center justify-between">
				<div class="flex items-center gap-3">
					<div
						class="flex h-9 w-9 items-center justify-center rounded-lg bg-zinc-800 text-zinc-300"
					>
						<User class="h-4 w-4" />
					</div>
					<div>
						<CardTitle class="text-base font-semibold">Personal Workspace</CardTitle>
						<CardDescription class="text-xs"
							>Your private applications and databases</CardDescription
						>
					</div>
				</div>
				{#if workspace.isPersonal}
					<Badge variant="secondary" class="gap-1 border-primary/30 bg-primary/10 text-primary">
						Active Workspace
					</Badge>
				{:else}
					<Button variant="outline" size="sm" onclick={() => switchToWorkspace(null)}>
						Switch to Personal
					</Button>
				{/if}
			</div>
		</CardHeader>
	</Card>

	<!-- Teams Grid -->
	<div class="space-y-3">
		<h2 class="text-sm font-semibold tracking-wider text-muted-foreground uppercase">
			Your Teams ({teams.length})
		</h2>

		{#if loading}
			<div class="grid gap-4 sm:grid-cols-2">
				<Card class="border-border/40 p-6">
					<div class="flex items-center gap-3">
						<div class="h-9 w-9 animate-pulse rounded-lg bg-muted"></div>
						<div class="space-y-2">
							<div class="h-4 w-32 animate-pulse rounded bg-muted"></div>
							<div class="h-3 w-20 animate-pulse rounded bg-muted"></div>
						</div>
					</div>
				</Card>
			</div>
		{:else if teams.length === 0}
			<Card class="border-dashed border-border/80 p-8 text-center">
				<div
					class="mx-auto flex h-12 w-12 items-center justify-center rounded-full bg-muted/50 text-muted-foreground"
				>
					<Users class="h-6 w-6" />
				</div>
				<h3 class="mt-3 text-base font-semibold text-foreground">No Teams Yet</h3>
				<p class="mx-auto mt-1 max-w-sm text-xs text-muted-foreground">
					You aren't part of any teams yet. Create a team to start collaborating with other
					developers.
				</p>
				<Button
					class="mt-4 gap-2"
					onclick={() => {
						createDialogOpen = true;
					}}
				>
					<Plus class="h-4 w-4" />
					Create Your First Team
				</Button>
			</Card>
		{:else}
			<div class="grid gap-4 sm:grid-cols-2">
				{#each teams as team (team.id)}
					<Card class="group border-border/60 bg-card/60 transition-colors hover:border-border">
						<CardHeader class="pb-3">
							<div class="flex items-start justify-between gap-3">
								<div class="flex items-center gap-3">
									<div
										class="flex h-9 w-9 items-center justify-center rounded-lg bg-primary/10 text-primary"
									>
										<Users class="h-4 w-4" />
									</div>
									<div>
										<CardTitle class="text-base font-semibold">{team.name}</CardTitle>
										<CardDescription class="text-xs">
											Created {getRelativeTime(team.createdAt)}
										</CardDescription>
									</div>
								</div>
								{#if team.isAdmin}
									<Badge
										variant="outline"
										class="gap-1 border-primary/40 bg-primary/5 text-[10px] text-primary"
									>
										<ShieldCheck class="h-3 w-3" />
										Admin
									</Badge>
								{:else}
									<Badge
										variant="outline"
										class="gap-1 border-zinc-700 bg-zinc-800/40 text-[10px] text-zinc-300"
									>
										<UserCheck class="h-3 w-3" />
										Member
									</Badge>
								{/if}
							</div>
						</CardHeader>
						<CardContent class="pt-0">
							<div class="flex items-center justify-between text-xs text-muted-foreground">
								<div class="flex gap-4">
									<span
										><strong>{team.memberCount}</strong>
										{team.memberCount === 1 ? 'member' : 'members'}</span
									>
									<span><strong>{team.appCount}</strong> apps</span>
									<span><strong>{team.databaseCount}</strong> databases</span>
								</div>
							</div>
							<div class="mt-4 flex items-center justify-between border-t border-border/40 pt-3">
								{#if workspace.activeOrgId === team.id}
									<Badge
										variant="secondary"
										class="border-primary/30 bg-primary/10 text-[11px] text-primary"
									>
										Active
									</Badge>
								{:else}
									<Button variant="ghost" size="sm" onclick={() => switchToWorkspace(team.id)}>
										Switch Workspace
									</Button>
								{/if}
								<Button
									href={resolve('/teams/[id]', { id: String(team.id) })}
									variant="outline"
									size="sm"
									class="gap-1"
								>
									Manage Team
									<ArrowRight class="h-3 w-3" />
								</Button>
							</div>
						</CardContent>
					</Card>
				{/each}
			</div>
		{/if}
	</div>
</div>

<!-- Create Team Modal Dialog -->
<Dialog.Root bind:open={createDialogOpen}>
	<Dialog.Content class="sm:max-w-md">
		<form onsubmit={handleCreateTeam}>
			<Dialog.Header>
				<Dialog.Title>Create New Team</Dialog.Title>
				<Dialog.Description>
					Organize applications, manage shared databases, and collaborate with your team.
				</Dialog.Description>
			</Dialog.Header>
			<div class="space-y-4 py-4">
				<div class="space-y-2">
					<Label for="team-name">Team Name</Label>
					<Input
						id="team-name"
						placeholder="e.g. Frontend Engineers, Track 1"
						bind:value={newTeamName}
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
				<Button type="submit" disabled={isCreating || !newTeamName.trim()}>
					{isCreating ? 'Creating...' : 'Create Team'}
				</Button>
			</Dialog.Footer>
		</form>
	</Dialog.Content>
</Dialog.Root>
