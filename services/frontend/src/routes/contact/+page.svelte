<script lang="ts">
	import { createApiClient } from '$lib/api/client';
	import { submitFeedback } from '$lib/api/feedback';
	import { ApiError } from '$lib/api/error';
	import { Button } from '$lib/components/ui/button';
	import {
		Card,
		CardContent,
		CardDescription,
		CardHeader,
		CardTitle
	} from '$lib/components/ui/card';
	import { Input } from '$lib/components/ui/input';
	import { Label } from '$lib/components/ui/label';
	import { SelectContent, SelectItem, SelectTrigger, Root } from '$lib/components/ui/select';
	import { toast } from 'svelte-sonner';
	import { showApiErrorToast } from '$lib/utils/toast.js';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { MessageSquare, Send } from 'lucide-svelte';
	import { page } from '$app/state';

	type FeedBackTypeKeys = keyof typeof feedbackTypes;

	const feedbackTypes = {
		Bug: 'BUG_REPORT',
		Suggestion: 'FEATURE_REQUEST'
	} as const;

	let { data } = $props();
	const apps = $derived(data.apps ?? []);
	const loadFailed = $derived(Boolean(data.loadFailed));
	const initialBugLocation = $derived(() => {
		const urlAppId = page.url.searchParams.get('appId');
		if (!urlAppId) return '-1';
		const idx = apps.findIndex((app) => app.id === Number(urlAppId));
		return idx !== -1 ? String(idx) : '-1';
	});

	let title = $state('');
	let description = $state('');
	let feedbackTypeKey = $state((Object.keys(feedbackTypes) as FeedBackTypeKeys[])[0]);
	let submitting = $state(false);
	let bugLocation = $state('-1');
	let reportCorrelationId = $state('');

	$effect(() => {
		bugLocation = initialBugLocation();
	});

	const api = createApiClient(fetch);

	const onSubmit = async (e: Event) => {
		e.preventDefault();

		const t = title.trim();
		const d = description.trim();

		if (!t) {
			toast.error('Title is required');
			return;
		}
		if (!d) {
			toast.error('Description is required');
			return;
		}

		const selectedAppId =
			bugLocation === '-1' || feedbackTypes[feedbackTypeKey] != 'BUG_REPORT'
				? 0
				: apps[Number(bugLocation)]?.id;

		submitting = true;
		try {
			await submitFeedback(api, {
				title: t,
				description: d,
				feedbackType: feedbackTypes[feedbackTypeKey],
				appId: selectedAppId,
				reportCorrelationId
			});
			toast.success('Thank you! Your feedback has been submitted successfully.');
		} catch (err) {
			if (err instanceof ApiError && err.status === 401) {
				await goto(resolve('/login'));
				return;
			}
			showApiErrorToast(err, 'Failed to submit feedback');
		} finally {
			submitting = false;
		}
	};
</script>

<div class="mx-auto w-full max-w-2xl space-y-6 py-4">
	<div class="flex flex-col gap-1">
		<h1 class="flex items-center gap-2 text-3xl font-semibold tracking-tight text-foreground">
			<MessageSquare class="h-8 w-8 text-primary" />
			Contact Us
		</h1>
		<p class="text-sm text-muted-foreground">
			Have a bug to report or a suggestion to share? We'd love to hear from you.
		</p>
	</div>

	<Card class="border-border/60 bg-card/70 shadow-lg backdrop-blur-sm">
		<CardHeader>
			<CardTitle>Submit Feedback</CardTitle>
			<CardDescription>
				Your feedback will be automatically routed to our development team on GitHub.
			</CardDescription>
		</CardHeader>
		<CardContent>
			<form onsubmit={onSubmit} class="space-y-5">
				<div class="space-y-2">
					<Label for="feedback-type">Category</Label>
					<Root type="single" bind:value={feedbackTypeKey}>
						<SelectTrigger id="feedback-type" class="w-full">
							<span>{feedbackTypeKey}</span>
						</SelectTrigger>
						<SelectContent>
							{#each Object.keys(feedbackTypes) as key (key)}
								<SelectItem value={key}>{key}</SelectItem>
							{/each}
						</SelectContent>
					</Root>
				</div>

				{#if feedbackTypeKey === 'Bug'}
					<div class="space-y-2">
						<Label for="bug-location">Tell us where this bug happened</Label>
						<div class="flex gap-2">
							<div class="w-1/3">
								<Root type="single" bind:value={bugLocation}>
									<SelectTrigger id="bug-location" class="w-full">
										<span>
											{bugLocation === '-1'
												? 'Platform'
												: (apps[Number(bugLocation)]?.appName ?? 'Unknown')}
										</span>
									</SelectTrigger>
									<SelectContent>
										<SelectItem value="-1">Platform</SelectItem>
										{#each apps as app, index (app.id)}
											<SelectItem value={String(index)}>{app.appName}</SelectItem>
										{/each}
									</SelectContent>
								</Root>
							</div>

							<div class="flex-1">
								<Input
									id="correlation-id"
									placeholder="Have a correlationId for us?"
									bind:value={reportCorrelationId}
									disabled={bugLocation === '-1' || submitting}
									class="w-full"
								/>
							</div>
						</div>
					</div>
				{/if}

				<div class="space-y-2">
					<Label for="title">Title</Label>
					<Input
						id="title"
						placeholder="Brief summary of the issue or idea"
						bind:value={title}
						disabled={submitting}
						class="w-full"
						required
					/>
				</div>

				<div class="space-y-2">
					<Label for="description">Description</Label>
					<textarea
						id="description"
						placeholder="Please provide details, steps to reproduce, or context..."
						bind:value={description}
						disabled={submitting}
						required
						class="h-32 w-full min-w-0 resize-none rounded-md border border-input bg-transparent px-3 py-2 text-base shadow-xs transition-[color,box-shadow] outline-none placeholder:text-muted-foreground focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 disabled:pointer-events-none disabled:cursor-not-allowed disabled:opacity-50 aria-invalid:border-destructive aria-invalid:ring-3 aria-invalid:ring-destructive/20 md:text-sm dark:bg-input/30 dark:aria-invalid:border-destructive/50 dark:aria-invalid:ring-destructive/40"
					></textarea>
				</div>

				<div class="pt-2">
					<Button type="submit" class="w-full gap-2 transition-all" disabled={submitting}>
						<Send class="h-4 w-4" />
						{submitting ? 'Submitting...' : 'Submit Feedback'}
					</Button>
				</div>
			</form>
		</CardContent>
	</Card>
</div>
