<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { login } from '$lib/api/auth';
	import { ApiError } from '$lib/api/error';
	import { redirectIfAuthenticated } from '$lib/auth/guards';
	import { setTokenPair } from '$lib/auth/token';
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
	import { LogIn } from 'lucide-svelte';

	let userName = $state('');
	let password = $state('');
	let loading = $state(false);
	let error = $state('');

	onMount(async () => {
		await redirectIfAuthenticated();
	});

	const submit = async (event: SubmitEvent) => {
		event.preventDefault();
		error = '';
		loading = true;

		try {
			const response = await login({ userName, password });
			setTokenPair(response.data.accessToken, response.data.refreshToken);
			await goto(resolve('/apps'));
		} catch (err) {
			if (err instanceof ApiError) {
				error = err.message;
			} else {
				error = 'Unexpected error while logging in';
			}
		} finally {
			loading = false;
		}
	};
</script>

<div class="mx-auto w-full max-w-md">
	<Card class="border-0 shadow-lg">
		<CardHeader class="space-y-2 text-center">
			<div class="mb-4 flex justify-center">
				<div class="flex h-12 w-12 items-center justify-center rounded-lg bg-primary">
					<LogIn class="h-6 w-6 text-primary-foreground" />
				</div>
			</div>
			<CardTitle class="text-3xl">Welcome Back</CardTitle>
			<CardDescription>Sign in to your account to continue</CardDescription>
		</CardHeader>
		<CardContent>
			<form onsubmit={submit} class="space-y-5">
				<div class="space-y-2">
					<Label for="username" class="text-sm font-medium">Username</Label>
					<Input
						id="username"
						placeholder="Enter your username"
						bind:value={userName}
						required
						disabled={loading}
						autocomplete="username"
					/>
				</div>

				<div class="space-y-2">
					<Label for="password" class="text-sm font-medium">Password</Label>
					<Input
						id="password"
						type="password"
						placeholder="Enter your password"
						bind:value={password}
						required
						disabled={loading}
						autocomplete="current-password"
					/>
				</div>

				{#if error}
					<div class="rounded-lg border border-red-200 bg-red-50 p-3">
						<p class="text-sm font-medium text-red-700">{error}</p>
					</div>
				{/if}

				<Button
					type="submit"
					disabled={loading || !userName || !password}
					class="h-10 w-full text-base"
				>
					{loading ? 'Signing in...' : 'Sign In'}
				</Button>
			</form>
		</CardContent>
	</Card>

	<p class="mt-6 text-center text-sm text-slate-600">
		Powered by <span class="font-semibold text-primary">Sh8t El5msa (Cloud Arch Ismailia)</span>
	</p>
</div>
