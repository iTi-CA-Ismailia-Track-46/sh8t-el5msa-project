<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { createApp } from '$lib/api/apps';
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
	import { Input } from '$lib/components/ui/input';
	import { Label } from '$lib/components/ui/label';
	import { SelectContent, SelectItem, SelectTrigger, Root } from '$lib/components/ui/select';
	import { toast } from 'svelte-sonner';
	import { Trash2, Plus, ArrowLeft } from 'lucide-svelte';
	import { getAppTypeLabel } from '$lib/utils/enum-mapper';

	let form = $state<{
		appName: string;
		repoUrl: string;
		branch: string;
		appType: 'SERVER' | 'STATIC';
		port?: number;
		buildCommand?: string;
		outputDir?: string;
		envVars: { name: string; value: string }[];
	}>({
		appName: '',
		repoUrl: '',
		branch: 'main',
		appType: 'SERVER',
		port: 3000,
		buildCommand: 'npm run build',
		outputDir: 'dist',
		envVars: []
	});

	let loading = $state(false);

	onMount(async () => {
		await redirectIfAnonymous();
	});

	const addEnvVar = () => {
		form.envVars = [...form.envVars, { name: '', value: '' }];
	};

	const removeEnvVar = (index: number) => {
		form.envVars = form.envVars.filter((_, i) => i !== index);
	};

	const submit = async (event: SubmitEvent) => {
		event.preventDefault();
		loading = true;

		const token = getAccessToken();
		if (!token) {
			loading = false;
			await goto(resolve('/login'));
			return;
		}

		try {
			const response = await createApp(token, {
				appName: form.appName,
				repoUrl: form.repoUrl,
				branch: form.branch,
				appType: form.appType,
				envVars: form.envVars,
				port: form.appType === 'SERVER' ? Number(form.port || 3000) : undefined,
				buildCommand: form.appType === 'STATIC' ? form.buildCommand : undefined,
				outputDir: form.appType === 'STATIC' ? form.outputDir : undefined
			});
			toast.success(`App created. Initial deployment: ${response.deployment.initialStatus}`);
			await goto(resolve('/apps/[id]', { id: String(response.app.id) }));
		} catch (err) {
			if (err instanceof ApiError) {
				toast.error(err.message);
			} else {
				toast.error('Failed to create app');
			}
		} finally {
			loading = false;
		}
	};
</script>

<div class="mx-auto max-w-2xl">
	<!-- Back button -->
	<a
		href={resolve('/apps')}
		class="mb-6 inline-flex items-center gap-2 text-primary hover:underline"
	>
		<ArrowLeft class="h-4 w-4" />
		<span>Back to Projects</span>
	</a>

	<!-- Main Card -->
	<Card class="bg-card/70 backdrop-blur">
		<CardHeader>
			<CardTitle class="text-3xl">Create New Application</CardTitle>
			<CardDescription>Set up a new application for deployment</CardDescription>
		</CardHeader>
		<CardContent>
			<form onsubmit={submit} class="space-y-8">
				<!-- Basic Info Section -->
				<div class="space-y-4">
					<h3 class="text-sm font-semibold tracking-wide text-foreground uppercase">
						Application Details
					</h3>

					<div class="space-y-2">
						<Label for="appName" class="text-sm font-medium">Application Name</Label>
						<Input
							id="appName"
							placeholder="My Application"
							bind:value={form.appName}
							required
							disabled={loading}
						/>
					</div>

					<div class="space-y-2">
						<Label for="repoUrl" class="text-sm font-medium">Repository URL</Label>
						<Input
							id="repoUrl"
							placeholder="https://github.com/org/repo"
							bind:value={form.repoUrl}
							required
							disabled={loading}
						/>
					</div>

					<div class="grid grid-cols-2 gap-4">
						<div class="space-y-2">
							<Label for="branch" class="text-sm font-medium">Branch</Label>
							<Input
								id="branch"
								placeholder="main"
								bind:value={form.branch}
								required
								disabled={loading}
							/>
						</div>

						<div class="space-y-2">
							<Label for="appType" class="text-sm font-medium">Application Type</Label>
							<Root type="single" bind:value={form.appType}>
								<SelectTrigger id="appType" class="w-full">
									<span>{getAppTypeLabel(form.appType)}</span>
								</SelectTrigger>
								<SelectContent>
									<SelectItem value="SERVER">Server</SelectItem>
									<SelectItem value="STATIC">Static</SelectItem>
								</SelectContent>
							</Root>
						</div>
					</div>
				</div>

				<!-- Deployment Config Section -->
				<div class="space-y-4 border-t border-border/50 pt-6">
					<h3 class="text-sm font-semibold tracking-wide text-foreground uppercase">
						Deployment Configuration
					</h3>

					{#if form.appType === 'SERVER'}
						<div class="space-y-2">
							<Label for="port" class="text-sm font-medium">Port</Label>
							<Input
								id="port"
								type="number"
								min="1"
								placeholder="3000"
								bind:value={form.port}
								required
								disabled={loading}
							/>
							<p class="text-xs text-muted-foreground/80">
								Port where your application listens for incoming requests.
							</p>
						</div>
					{:else if form.appType === 'STATIC'}
						<div class="space-y-2">
							<Label for="buildCommand" class="text-sm font-medium">Build Command</Label>
							<Input
								id="buildCommand"
								placeholder="npm run build"
								bind:value={form.buildCommand}
								required
								disabled={loading}
							/>
							<p class="text-xs text-muted-foreground/80">
								The command used to build your application (e.g., npm run build).
							</p>
						</div>

						<div class="space-y-2">
							<Label for="outputDir" class="text-sm font-medium">Output Directory</Label>
							<Input
								id="outputDir"
								placeholder="dist"
								bind:value={form.outputDir}
								required
								disabled={loading}
							/>
							<p class="text-xs text-muted-foreground/80">
								The directory where your build process outputs static files.
							</p>
						</div>
					{/if}
				</div>

				<!-- Environment Variables Section -->
				<div class="space-y-4 border-t border-border/50 pt-6">
					<div class="flex items-center justify-between">
						<h3 class="text-sm font-semibold tracking-wide text-foreground uppercase">
							Environment Variables
						</h3>
						<Button
							type="button"
							variant="outline"
							size="sm"
							onclick={addEnvVar}
							disabled={loading}
							class="flex items-center gap-2"
						>
							<Plus class="h-3 w-3" />
							Add Variable
						</Button>
					</div>

					{#if form.envVars.length === 0}
						<p class="py-4 text-center text-sm text-muted-foreground italic">
							No environment variables added yet.
						</p>
					{:else}
						<div class="space-y-3">
							{#each form.envVars as envVar, index (index)}
								<div class="flex items-end gap-3 rounded-lg border border-border/40 p-3">
									<div class="flex-1 space-y-2">
										<Label class="text-[10px] tracking-wider text-muted-foreground uppercase"
											>Name</Label
										>
										<Input
											placeholder="VARIABLE_NAME"
											bind:value={envVar.name}
											disabled={loading}
										/>
									</div>
									<div class="flex-1 space-y-2">
										<Label class="text-[10px] tracking-wider text-muted-foreground uppercase"
											>Value</Label
										>
										<Input placeholder="value" bind:value={envVar.value} disabled={loading} />
									</div>
									<Button
										type="button"
										variant="ghost"
										size="icon-sm"
										onclick={() => removeEnvVar(index)}
										disabled={loading}
										class="text-destructive hover:text-destructive"
									>
										<Trash2 class="h-4 w-4" />
									</Button>
								</div>
							{/each}
						</div>
					{/if}
				</div>

				<!-- Submit Button -->
				<div class="flex gap-3 border-t border-border/50 pt-6">
					<Button
						type="submit"
						disabled={loading || !form.appName || !form.repoUrl}
						class="h-10 flex-1"
					>
						{loading ? 'Creating Application...' : 'Create Application'}
					</Button>
					<a href={resolve('/apps')}>
						<Button type="button" variant="outline" class="h-10" disabled={loading}>Cancel</Button>
					</a>
				</div>
			</form>
		</CardContent>
	</Card>
</div>
