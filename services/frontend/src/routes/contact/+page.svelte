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

	const feedbackTypes: Record<string, string> = {
		Bug: 'BUG_REPORT',
		Suggestion: 'FEATURE_REQUEST'
	};

	let title = $state('');
	let description = $state('');
	let feedbackTypeKey = $state(Object.keys(feedbackTypes)[0]);
	let submitting = $state(false);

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

		submitting = true;
		try {
			await submitFeedback(api, {
				title: t,
				description: d,
				feedbackType: feedbackTypes[feedbackTypeKey]
			});
			toast.success('Thank you! Your feedback has been submitted successfully.');
			title = '';
			description = '';
			feedbackTypeKey = Object.keys(feedbackTypes)[0];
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
		<h1 class="text-3xl font-semibold tracking-tight text-foreground flex items-center gap-2">
			<MessageSquare class="h-8 w-8 text-primary" />
			Contact Us
		</h1>
		<p class="text-sm text-muted-foreground">
			Have a bug to report or a suggestion to share? We'd love to hear from you.
		</p>
	</div>

	<Card class="bg-card/70 backdrop-blur-sm border-border/60 shadow-lg">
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
							{#each Object.keys(feedbackTypes) as key}
								<SelectItem value={key}>{key}</SelectItem>
							{/each}
						</SelectContent>
					</Root>
				</div>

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
						class="w-full min-w-0 rounded-md border border-input bg-transparent px-3 py-2 text-base shadow-xs transition-[color,box-shadow] outline-none placeholder:text-muted-foreground focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 disabled:pointer-events-none disabled:cursor-not-allowed disabled:opacity-50 aria-invalid:border-destructive aria-invalid:ring-3 aria-invalid:ring-destructive/20 md:text-sm dark:bg-input/30 dark:aria-invalid:border-destructive/50 dark:aria-invalid:ring-destructive/40 h-32 resize-none"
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
