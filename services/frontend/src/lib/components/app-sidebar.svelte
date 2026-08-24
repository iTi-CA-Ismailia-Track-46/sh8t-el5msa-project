<script lang="ts">
	import { resolve } from '$app/paths';
	import { page } from '$app/state';
	import { mode, setMode } from 'mode-watcher';
	import { Button } from '$lib/components/ui/button';
	import * as DropdownMenu from '$lib/components/ui/dropdown-menu';
	import * as Sidebar from '$lib/components/ui/sidebar';
	import ItiLogo from './iti-logo.svelte';
	import WorkspaceSwitcher from './workspace-switcher.svelte';
	import { workspace } from '$lib/stores/workspace.svelte';
	import { onMount } from 'svelte';
	import {
		BookOpen,
		Database,
		LayoutGrid,
		LogOut,
		Moon,
		PlusCircle,
		Settings,
		Sun,
		UserCircle,
		MessageSquare,
		Users
	} from 'lucide-svelte';

	interface Props {
		onLogout?: () => void;
	}

	let { onLogout }: Props = $props();

	onMount(() => {
		workspace.loadOrganizations();
	});

	const sidebar = Sidebar.useSidebar();

	const appNavItems = [
		{ label: 'Apps', href: '/apps', icon: LayoutGrid },
		{ label: 'New App', href: '/apps/new', icon: PlusCircle }
	] as const;

	const databaseNavItems = [{ label: 'Databases', href: '/databases', icon: Database }] as const;

	const workspaceNavItems = [
		{ label: 'Teams', href: '/teams', icon: Users },
		{ label: 'Documentation', href: '/docs', icon: BookOpen },
		{ label: 'Global Settings', href: '/settings', icon: Settings },
		{ label: 'Contact Us', href: '/contact', icon: MessageSquare }
	] as const;

	const currentPath = $derived(page.url.pathname);
	const isDarkMode = $derived(mode.current === 'dark');

	const isActiveRoute = (href: string) => {
		if (href === '/apps') {
			return (
				currentPath === '/apps' ||
				(currentPath.startsWith('/apps/') && !currentPath.startsWith('/apps/new'))
			);
		}
		return currentPath === href || currentPath.startsWith(`${href}/`);
	};
</script>

<Sidebar.Root collapsible="icon" variant="inset" class="border-border">
	<Sidebar.Header class="gap-2 py-4">
		<a href={resolve('/apps')} class="flex items-center gap-4 px-2">
			<ItiLogo class="h-14 w-auto shrink-0" />
			{#if sidebar.open}
				<div class="flex flex-col leading-tight">
					<span class="text-sm font-semibold text-sidebar-foreground">Sh8t El5msa</span>
					<span class="text-[11px] text-sidebar-foreground/60">Deployment Platform</span>
				</div>
			{/if}
		</a>
		{#if sidebar.open}
			<WorkspaceSwitcher />
		{/if}
	</Sidebar.Header>

	<Sidebar.Content class="px-2">
		<Sidebar.Group>
			<Sidebar.GroupLabel class="text-[11px] tracking-widest text-sidebar-foreground/50 uppercase">
				Apps
			</Sidebar.GroupLabel>
			<Sidebar.Menu class="space-y-1">
				{#each appNavItems as item (item.href)}
					{@const Icon = item.icon}
					<Sidebar.MenuItem>
						<Sidebar.MenuButton isActive={isActiveRoute(item.href)} tooltipContent={item.label}>
							{#snippet child({ props })}
								<a {...props} href={resolve(item.href)}>
									<Icon />
									<span>{item.label}</span>
								</a>
							{/snippet}
						</Sidebar.MenuButton>
					</Sidebar.MenuItem>
				{/each}
			</Sidebar.Menu>
		</Sidebar.Group>
		<Sidebar.Group>
			<Sidebar.GroupLabel class="text-[11px] tracking-widest text-sidebar-foreground/50 uppercase">
				Databases
			</Sidebar.GroupLabel>
			<Sidebar.Menu class="space-y-1">
				{#each databaseNavItems as item (item.href)}
					{@const Icon = item.icon}
					<Sidebar.MenuItem>
						<Sidebar.MenuButton isActive={isActiveRoute(item.href)} tooltipContent={item.label}>
							{#snippet child({ props })}
								<a {...props} href={resolve(item.href)}>
									<Icon />
									<span>{item.label}</span>
								</a>
							{/snippet}
						</Sidebar.MenuButton>
					</Sidebar.MenuItem>
				{/each}
			</Sidebar.Menu>
		</Sidebar.Group>
		<Sidebar.Group>
			<Sidebar.GroupLabel class="text-[11px] tracking-widest text-sidebar-foreground/50 uppercase">
				Workspace
			</Sidebar.GroupLabel>
			<Sidebar.Menu class="space-y-1">
				{#each workspaceNavItems as item (item.href)}
					{@const Icon = item.icon}
					<Sidebar.MenuItem>
						<Sidebar.MenuButton isActive={isActiveRoute(item.href)} tooltipContent={item.label}>
							{#snippet child({ props })}
								<a {...props} href={resolve(item.href)}>
									<Icon />
									<span>{item.label}</span>
								</a>
							{/snippet}
						</Sidebar.MenuButton>
					</Sidebar.MenuItem>
				{/each}
			</Sidebar.Menu>
		</Sidebar.Group>
	</Sidebar.Content>

	<Sidebar.Footer class="gap-2 px-3 pb-4">
		<DropdownMenu.Root>
			<DropdownMenu.Trigger class="w-full">
				{#snippet child({ props })}
					<Button {...props} variant="ghost" class="h-9 w-full justify-between gap-2 px-2">
						<span class="flex items-center gap-2">
							{#if isDarkMode}
								<Moon class="h-4 w-4" />
							{:else}
								<Sun class="h-4 w-4" />
							{/if}
							{#if sidebar.open}Appearance{/if}
						</span>
						{#if sidebar.open}
							<span class="text-[10px] font-bold tracking-wider text-muted-foreground uppercase">
								{isDarkMode ? 'Dark' : 'Light'}
							</span>
						{/if}
					</Button>
				{/snippet}
			</DropdownMenu.Trigger>
			<DropdownMenu.Content align="end" class="w-44">
				<DropdownMenu.Label>Theme</DropdownMenu.Label>
				<DropdownMenu.Separator />
				<DropdownMenu.Item onSelect={() => setMode('light')}>
					<Sun class="mr-2 h-4 w-4" />
					Light
				</DropdownMenu.Item>
				<DropdownMenu.Item onSelect={() => setMode('dark')}>
					<Moon class="mr-2 h-4 w-4" />
					Dark
				</DropdownMenu.Item>
				<DropdownMenu.Item onSelect={() => setMode('system')}>
					<Settings class="mr-2 h-4 w-4" />
					System
				</DropdownMenu.Item>
			</DropdownMenu.Content>
		</DropdownMenu.Root>

		<DropdownMenu.Root>
			<DropdownMenu.Trigger class="w-full">
				{#snippet child({ props })}
					<Button {...props} variant="ghost" class="h-9 w-full justify-between gap-2 px-2">
						<span class="flex items-center gap-2">
							<UserCircle class="h-4 w-4" />
							{#if sidebar.open}{page.data.user?.userName || 'Account'}{/if}
						</span>
						{#if sidebar.open}
							<span class="text-[10px] font-bold tracking-wider text-muted-foreground uppercase">
								Manage
							</span>
						{/if}
					</Button>
				{/snippet}
			</DropdownMenu.Trigger>
			<DropdownMenu.Content align="end" class="w-44">
				<DropdownMenu.Label>
					<div class="flex flex-col">
						<span class="text-xs text-muted-foreground">Logged in as</span>
						<span class="truncate text-sm font-semibold">{page.data.user?.userName || 'User'}</span>
					</div>
				</DropdownMenu.Label>
				<DropdownMenu.Separator />
				<DropdownMenu.Item variant="destructive" onSelect={() => onLogout?.()}>
					<LogOut class="mr-2 h-4 w-4" />
					Log out
				</DropdownMenu.Item>
			</DropdownMenu.Content>
		</DropdownMenu.Root>
	</Sidebar.Footer>
</Sidebar.Root>
