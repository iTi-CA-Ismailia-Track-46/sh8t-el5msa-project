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

<div class="w-full max-w-md mx-auto">
	<Card class="border-0 shadow-lg">
		<CardHeader class="text-center space-y-2">
			<div class="flex justify-center mb-4">
				<div class="w-12 h-12 bg-primary rounded-lg flex items-center justify-center">
					<LogIn class="w-6 h-6 text-primary-foreground" />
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
					<div class="bg-red-50 border border-red-200 rounded-lg p-3">
						<p class="text-red-700 text-sm font-medium">{error}</p>
					</div>
				{/if}

				<Button
					type="submit"
					disabled={loading || !userName || !password}
					class="w-full h-10 text-base"
				>
					{loading ? 'Signing in...' : 'Sign In'}
				</Button>
			</form>
		</CardContent>
	</Card>

	<p class="text-center text-slate-600 text-sm mt-6">
		Powered by <span class="font-semibold text-primary">Sh8t El5msa (Cloud Arch Ismailia)</span>
	</p>
</div>
