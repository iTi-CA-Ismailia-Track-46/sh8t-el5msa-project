<script lang="ts">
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
	import ItiLogo from '$lib/components/iti-logo.svelte';

	let { form } = $props();

	let userName = $state('');
	let password = $state('');
</script>

<div class="mx-auto w-full max-w-md">
	<Card class="border-0 shadow-lg">
		<CardHeader class="space-y-2 text-center">
			<div class="mb-4 flex justify-center">
				<div class="flex h-18 w-auto items-center justify-center rounded-lg">
					<ItiLogo class="h-20 w-auto text-primary-foreground" />
				</div>
			</div>
			<CardTitle class="text-3xl">Welcome Back</CardTitle>
			<CardDescription>Sign in to your account to continue</CardDescription>
		</CardHeader>
		<CardContent>
			<form method="POST" class="space-y-5">
				<div class="space-y-2">
					<Label for="username" class="text-sm font-medium">Username</Label>
					<Input
						id="username"
						placeholder="Enter your username"
						name="userName"
						bind:value={userName}
						required
						autocomplete="username"
					/>
				</div>

				<div class="space-y-2">
					<Label for="password" class="text-sm font-medium">Password</Label>
					<Input
						id="password"
						type="password"
						placeholder="Enter your password"
						name="password"
						bind:value={password}
						required
						autocomplete="current-password"
					/>
				</div>

				<Button type="submit" disabled={!userName || !password} class="h-10 w-full text-base">
					Sign In
				</Button>
				{#if form?.message}
					<p class="text-center text-sm text-destructive">{form.message}</p>
				{/if}
			</form>
		</CardContent>
	</Card>

	<p class="mt-6 text-center text-sm text-slate-600">
		Powered by <span class="font-semibold text-primary">Sh8t El5msa (Cloud Arch Ismailia)</span>
	</p>
</div>
