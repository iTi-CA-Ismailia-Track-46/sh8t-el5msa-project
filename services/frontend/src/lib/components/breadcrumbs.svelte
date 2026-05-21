<script lang="ts">
	import { page } from '$app/state';
	import { resolve } from '$app/paths';
	import { writable } from 'svelte/store';
	import * as Breadcrumb from '$lib/components/ui/breadcrumb';
	import { getAppContext } from '$lib/contexts/app-context';

	const appContext = getAppContext();
	const detailsStore = appContext?.details ?? writable(null);

	const getLabel = (segment: string, index: number, segments: string[], appName?: string) => {
		if (segment === 'apps') return 'Projects';
		if (segment === 'new') return 'New Project';
		if (segment === 'deployments') return 'Deployments';
		if (segment === 'logs') return 'Logs';
		if (segment === 'settings') return 'Settings';
		if (segment === 'docs') return 'Documentation';

		const appId = page.params.id;
		if (appId && segment === appId) {
			return appName || `App ${appId}`;
		}

		const prevSegment = segments[index - 1];
		if (prevSegment === 'deployments') {
			return `Deployment ${segment}`;
		}

		return segment
			.split('-')
			.map((part) => part.charAt(0).toUpperCase() + part.slice(1))
			.join(' ');
	};

	const breadcrumbs = $derived.by(() => {
		const segments = page.url.pathname.split('/').filter(Boolean);
		const appName = $detailsStore?.app.appName;
		let path = '';

		return segments.map((segment, index) => {
			path += `/${segment}`;
			return {
				label: getLabel(segment, index, segments, appName),
				href: path,
				isLast: index === segments.length - 1
			};
		});
	});
</script>

{#if breadcrumbs.length > 0}
	<Breadcrumb.Root>
		<Breadcrumb.List>
			{#each breadcrumbs as crumb (crumb.href)}
				<Breadcrumb.Item>
					{#if crumb.isLast}
						<Breadcrumb.Page>{crumb.label}</Breadcrumb.Page>
					{:else}
						<Breadcrumb.Link href={resolve(crumb.href as any)}>{crumb.label}</Breadcrumb.Link>
					{/if}
				</Breadcrumb.Item>
				{#if !crumb.isLast}
					<Breadcrumb.Separator />
				{/if}
			{/each}
		</Breadcrumb.List>
	</Breadcrumb.Root>
{/if}
