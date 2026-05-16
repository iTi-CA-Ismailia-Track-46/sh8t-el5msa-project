<script lang="ts">
	import { onMount } from 'svelte';
	import { resolve } from '$app/paths';
	import { getApps } from '$lib/api/apps';
	import { ApiError } from '$lib/api/error';
	import { redirectIfAnonymous } from '$lib/auth/guards';
	import { getAccessToken } from '$lib/auth/token';
	import { Button } from '$lib/components/ui/button';
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Plus, ExternalLink, Server, Box } from 'lucide-svelte';
	import type { components } from '$lib/types/generated';

	let apps = $state<components['schemas']['AppDto'][]>([]);
	let loading = $state(true);
	let error = $state('');

	onMount(async () => {
		const allowed = await redirectIfAnonymous();
		if (!allowed) return;

		const token = getAccessToken();
		if (!token) return;

		try {
			apps = await getApps(token);
			console.log(apps);
		} catch (err) {
			if (err instanceof ApiError) {
				error = err.message;
			} else {
				error = 'Failed to load apps';
			}
		} finally {
			loading = false;
		}
	});

	const getStatusColor = (status: string) => {
		const lower = status?.toLowerCase() || '';
		if (lower.includes('success') || lower.includes('completed'))
			return 'bg-green-100 text-green-800';
		if (lower.includes('failed') || lower.includes('error')) return 'bg-red-100 text-red-800';
		if (lower.includes('pending') || lower.includes('in_progress'))
			return 'bg-blue-100 text-blue-800';
		return 'bg-gray-100 text-gray-800';
	};

	const getAppIcon = (status: string) => {
		const lower = status?.toLowerCase() || '';
		return lower.includes('success') || lower.includes('completed') ? Server : Box;
	};
</script>

<div class="max-w-6xl mx-auto">
	<!-- Header -->
	<div class="flex items-center justify-between mb-8">
		<div>
			<h1 class="text-4xl font-bold text-slate-900">Applications</h1>
			<p class="text-slate-600 mt-2">Manage and monitor your deployed applications</p>
		</div>
		<a href={resolve('/apps/new')}>
			<Button class="flex items-center gap-2">
				<Plus class="w-4 h-4" />
				New Application
			</Button>
		</a>
	</div>

	{#if loading}
		<Card>
			<CardContent class="flex items-center justify-center py-12">
				<p class="text-lg text-slate-600">Loading your applications...</p>
			</CardContent>
		</Card>
	{:else if error}
		<Card class="border-red-200 bg-red-50">
			<CardContent class="pt-6">
				<p class="text-red-700 font-medium">{error}</p>
			</CardContent>
		</Card>
	{:else if apps.length === 0}
		<Card class="border-dashed">
			<CardContent class="flex flex-col items-center justify-center py-16">
				<Box class="w-12 h-12 text-slate-300 mb-4" />
				<p class="text-slate-600 text-lg font-medium">No applications yet</p>
				<p class="text-slate-500 text-sm mt-1 mb-6">Create your first application to get started</p>
				<a href={resolve('/apps/new')}>
					<Button>
						<Plus class="w-4 h-4 mr-2" />
						Create Application
					</Button>
				</a>
			</CardContent>
		</Card>
	{:else}
		<div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
			{#each apps as app (app.id)}
				<a href={resolve('/apps/[id]', { id: String(app.id) })} class="group">
					<Card
						class="h-full cursor-pointer transition-all hover:shadow-lg hover:border-primary/20 border-2 border-transparent"
					>
						<CardHeader>
							<div class="flex items-start justify-between">
								<div class="flex-1">
									<CardTitle class="text-xl group-hover:text-primary transition-colors"
										>{app.appName}</CardTitle
									>
									<CardDescription class="mt-1">App ID: {app.id}</CardDescription>
								</div>
								<span
									class="px-3 py-1 rounded-full text-xs font-semibold {getStatusColor(app.status)}"
								>
									{app.status}
								</span>
							</div>
						</CardHeader>
						<CardContent class="space-y-3">
							{#if app.url}
								<div>
									<p class="text-xs text-slate-600 mb-1 font-medium">Application URL</p>
									<a
										href={app.url}
										target="_blank"
										rel="noopener noreferrer"
										class="flex items-center gap-1 text-primary hover:underline text-sm font-medium group/link"
										onclick={(e) => e.stopPropagation()}
									>
										<span class="truncate">{app.url}</span>
										<ExternalLink class="w-3 h-3 flex-shrink-0" />
									</a>
								</div>
							{/if}
							<div class="pt-2 border-t">
								<p class="text-xs text-slate-600 font-medium">Click to view details →</p>
							</div>
						</CardContent>
					</Card>
				</a>
			{/each}
		</div>
	{/if}
</div>
