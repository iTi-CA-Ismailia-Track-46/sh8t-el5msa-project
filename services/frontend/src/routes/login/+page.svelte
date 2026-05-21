<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { login } from '$lib/api/auth';
	import { ApiError } from '$lib/api/error';
	import { redirectIfAuthenticated } from '$lib/auth/guards';
	import { setTokenPair } from '$lib/auth/token';
	import { authUser } from '$lib/auth/user.svelte';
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
	import { toast } from 'svelte-sonner';
	import { LogIn } from 'lucide-svelte';
	import ItiLogo from '$lib/components/iti-logo.svelte';

	let userName = $state('');
	let password = $state('');
	let loading = $state(false);

	onMount(async () => {
		await redirectIfAuthenticated();
	});

	const submit = async (event: SubmitEvent) => {
		event.preventDefault();
		loading = true;

		try {
			const response = await login({ userName, password });
			setTokenPair(response.data.accessToken, response.data.refreshToken);
			authUser.setUser({ userName });
			await goto(resolve('/apps'));
		} catch (err) {
			if (err instanceof ApiError) {
				toast.error(err.message);
			} else {
				toast.error('Unexpected error while logging in');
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
				<div class="flex h-18 w-auto items-center justify-center rounded-lg">
					<ItiLogo class="h-20 w-auto text-primary-foreground" />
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
