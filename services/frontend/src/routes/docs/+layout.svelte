<script lang="ts">
	import { page } from '$app/state';
	import { mode, setMode } from 'mode-watcher';
	import { resolve } from '$app/paths';
	import { Button } from '$lib/components/ui/button';
	import * as DropdownMenu from '$lib/components/ui/dropdown-menu';
	import ItiLogo from '$lib/components/iti-logo.svelte';
	import {
		BookOpen,
		Layers,
		Cpu,
		Workflow,
		CheckCircle2,
		Sun,
		Moon,
		Settings,
		ExternalLink,
		Menu,
		X,
		Terminal,
		Wrench,
		ShieldCheck,
		FileCode,
		Server
	} from 'lucide-svelte';

	let { children, data } = $props();
	const user = $derived(data?.user ?? null);
	const isLoggedIn = $derived(Boolean(user));

	let mobileMenuOpen = $state(false);

	const navItems = [
		{ label: 'Overview', href: '/docs', icon: BookOpen },
		{ label: 'Architecture', href: '/docs/architecture', icon: Layers },
		{ label: 'Services Specs', href: '/docs/services', icon: Cpu },
		{ label: 'Infrastructure', href: '/docs/infrastructure', icon: Server },
		{ label: 'System Workflows', href: '/docs/workflows', icon: Workflow },
		{ label: 'User Guide', href: '/docs/guide', icon: CheckCircle2 },
		{ label: 'Developer Guide', href: '/docs/dev-guide', icon: Terminal },
		{ label: 'Operations & SRE', href: '/docs/operations', icon: Wrench },
		{ label: 'Security & Sandboxing', href: '/docs/security', icon: ShieldCheck },
		{ label: 'API Reference', href: '/docs/api-reference', icon: FileCode }
	] as const;

	const currentPath = $derived(page.url.pathname);
	const isDarkMode = $derived(mode.current === 'dark');

	const isActiveRoute = (href: string) => {
		if (href === '/docs') {
			return currentPath === '/docs' || currentPath === '/docs/';
		}
		return currentPath.startsWith(href);
	};
</script>

<div class="min-h-screen bg-background text-foreground antialiased selection:bg-primary/20">
	<!-- Top Navigation Header (Matching dashboard design) -->
	<header
		class="sticky top-0 z-40 w-full border-b border-border/60 bg-background/80 backdrop-blur-md"
	>
		<div class="mx-auto flex h-16 max-w-screen-2xl items-center justify-between px-8 md:px-10">
			<div class="flex items-center gap-3">
				<a href={resolve('/docs')} class="flex items-center gap-3">
					<ItiLogo class="h-10 w-auto shrink-0" />
					<div class="flex flex-col leading-tight">
						<span class="text-sm font-semibold tracking-tight">Sh8t El5msa</span>
						<span class="text-[10px] font-semibold tracking-wider text-muted-foreground uppercase">
							Documentation
						</span>
					</div>
				</a>
			</div>

			<!-- Desktop Actions & Theme -->
			<div class="hidden items-center gap-4 md:flex">
				<!-- Theme Selector -->
				<DropdownMenu.Root>
					<DropdownMenu.Trigger>
						{#snippet child({ props })}
							<Button {...props} variant="ghost" size="icon" class="h-9 w-9">
								{#if isDarkMode}
									<Moon class="h-4 w-4" />
								{:else}
									<Sun class="h-4 w-4" />
								{/if}
							</Button>
						{/snippet}
					</DropdownMenu.Trigger>
					<DropdownMenu.Content align="end" class="w-36 border-border">
						<DropdownMenu.Item onSelect={() => setMode('light')}>
							<Sun class="mr-2 h-4 w-4" /> Light
						</DropdownMenu.Item>
						<DropdownMenu.Item onSelect={() => setMode('dark')}>
							<Moon class="mr-2 h-4 w-4" /> Dark
						</DropdownMenu.Item>
						<DropdownMenu.Item onSelect={() => setMode('system')}>
							<Settings class="mr-2 h-4 w-4" /> System
						</DropdownMenu.Item>
					</DropdownMenu.Content>
				</DropdownMenu.Root>

				{#if isLoggedIn}
					<Button href={resolve('/apps')} size="sm" class="gap-2 font-semibold">
						Go to Console
					</Button>
				{:else}
					<Button
						href={resolve('/login')}
						size="sm"
						variant="outline"
						class="gap-2 border-border font-semibold"
					>
						Sign In
						<ExternalLink class="h-3.5 w-3.5" />
					</Button>
				{/if}
			</div>

			<!-- Mobile Menu Button -->
			<button
				class="flex h-9 w-9 items-center justify-center rounded-md border border-border bg-background md:hidden"
				onclick={() => (mobileMenuOpen = !mobileMenuOpen)}
				aria-label="Toggle menu"
			>
				{#if mobileMenuOpen}
					<X class="h-4 w-4" />
				{:else}
					<Menu class="h-4 w-4" />
				{/if}
			</button>
		</div>
	</header>

	<!-- Mobile Menu Drawer -->
	{#if mobileMenuOpen}
		<div
			class="fixed inset-x-0 top-16 z-30 border-b border-border bg-background/95 p-6 backdrop-blur-lg md:hidden"
		>
			<nav class="flex flex-col gap-3">
				{#each navItems as item (item.href)}
					{@const Icon = item.icon}
					<a
						class="flex items-center gap-3 rounded-lg px-3 py-2.5 text-left text-sm font-semibold transition-colors {isActiveRoute(
							item.href
						)
							? 'bg-primary/10 text-primary'
							: 'text-muted-foreground hover:bg-accent hover:text-foreground'}"
						href={resolve(item.href)}
						onclick={() => (mobileMenuOpen = false)}
					>
						<Icon class="h-4 w-4" />
						{item.label}
					</a>
				{/each}
				<hr class="my-2 border-border/60" />
				<div class="flex items-center justify-between px-3 py-2">
					<span class="text-sm font-semibold text-muted-foreground">Theme</span>
					<div class="flex gap-2">
						<Button
							variant="outline"
							size="xs"
							onclick={() => setMode('light')}
							class="border-border">Light</Button
						>
						<Button
							variant="outline"
							size="xs"
							onclick={() => setMode('dark')}
							class="border-border">Dark</Button
						>
					</div>
				</div>
				{#if isLoggedIn}
					<a
						href={resolve('/apps')}
						class="mt-2 flex items-center justify-center gap-2 rounded-lg bg-primary py-2.5 text-sm font-semibold text-primary-foreground"
					>
						Go to Console
					</a>
				{:else}
					<a
						href={resolve('/login')}
						class="mt-2 flex items-center justify-center gap-2 rounded-lg border border-border py-2.5 text-sm font-semibold"
					>
						Sign In
					</a>
				{/if}
			</nav>
		</div>
	{/if}

	<!-- Subpage Wrapper -->
	<div class="mx-auto max-w-screen-2xl px-8 py-10 md:px-10">
		<div class="flex flex-col gap-12 md:flex-row">
			<!-- Desktop Styled Sidebar (Matches AppSidebar theming) -->
			<aside
				class="sticky top-24 hidden h-[calc(100vh-8rem)] w-64 shrink-0 overflow-y-auto border-r border-border/30 pr-6 md:block"
			>
				<p class="mb-4 text-[10px] font-bold tracking-widest text-muted-foreground/60 uppercase">
					Documentation
				</p>
				<nav class="flex flex-col gap-1.5">
					{#each navItems as item (item.href)}
						{@const Icon = item.icon}
						<a
							class="flex items-center gap-3 rounded-lg px-3 py-2 text-left text-sm font-medium transition-all {isActiveRoute(
								item.href
							)
								? 'bg-primary/10 font-semibold text-primary'
								: 'text-muted-foreground hover:bg-accent/80 hover:text-foreground'}"
							href={resolve(item.href)}
						>
							<Icon class="h-4 w-4" />
							{item.label}
						</a>
					{/each}
				</nav>
			</aside>

			<!-- Subpage Injector -->
			<main class="min-w-0 flex-1 space-y-12 pb-24">
				{@render children()}
			</main>
		</div>
	</div>

	<!-- Footer -->
	<footer class="border-t border-border/40 bg-muted/10 py-8">
		<div class="mx-auto max-w-7xl px-6 text-center text-xs text-muted-foreground">
			<p>© 2026 Sh8t El5msa Platform. Open documentation resources for technical review.</p>
		</div>
	</footer>
</div>
