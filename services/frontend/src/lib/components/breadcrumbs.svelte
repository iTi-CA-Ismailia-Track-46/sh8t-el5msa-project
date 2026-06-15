<script lang="ts">
	import { page } from '$app/state';
	import { resolve } from '$app/paths';
	import * as Breadcrumb from '$lib/components/ui/breadcrumb';

	const getLabel = (segment: string, index: number, segments: string[], appName?: string) => {
		if (segment === 'apps') return 'Apps';
		if (segment === 'databases') return 'Databases';
		const prevSegment = segments[index - 1];
		if (segment === 'new' && prevSegment === 'apps') return 'New App';
		if (segment === 'deployments') return 'Deployments';
		if (segment === 'logs') return 'Logs';
		if (segment === 'settings') return 'Settings';
		if (segment === 'docs') return 'Documentation';

		const appId = page.params.id;
		if (appId && segment === appId) {
			return appName || `App ${appId}`;
		}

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
		const appName = page.data.details?.app?.appName;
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
						<!-- eslint-disable-next-line @typescript-eslint/no-explicit-any -->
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
