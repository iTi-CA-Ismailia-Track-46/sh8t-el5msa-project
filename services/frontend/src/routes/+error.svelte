<script lang="ts">
	import { page } from '$app/stores';
	import {
		Card,
		CardContent,
		CardHeader,
		CardTitle,
		CardDescription
	} from '$lib/components/ui/card';
	import { Button } from '$lib/components/ui/button';
</script>

<div class="flex flex-1 flex-col items-center justify-center">
	<Card class="w-[400px]">
		<CardHeader>
			<CardTitle class="text-center text-4xl font-bold">{$page.status}</CardTitle>
			<CardDescription class="text-center text-lg">
				{#if $page.status === 404}
					Page Not Found
				{:else if $page.status === 500}
					Internal Server Error
				{:else}
					Something Went Wrong
				{/if}
			</CardDescription>
		</CardHeader>
		<CardContent class="text-center">
			<p class="mb-4">{$page.error?.message || 'An unexpected error occurred.'}</p>
			<Button href="/">Go to Home</Button>
		</CardContent>
	</Card>
</div>
