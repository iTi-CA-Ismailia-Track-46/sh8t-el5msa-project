<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { createApp } from '$lib/api/apps';
	import { ApiError } from '$lib/api/error';
	import type { ApiProblemDetail } from '$lib/types/api';
	import { redirectIfAnonymous } from '$lib/auth/guards';
	import { getAccessToken } from '$lib/auth/token';
	import { getRepositories, type Repository } from '$lib/api/github';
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
	import { Trash2, Plus, ArrowLeft, AlertCircle, Loader2 } from 'lucide-svelte';
	import { getAppTypeLabel, getStatusLabel } from '$lib/utils/enum-mapper';
	import { createAppSchema, type CreateAppValues } from '$lib/schemas/app';

	let form = $state<CreateAppValues>({
		appName: '',
		repoUrl: '',
		branch: 'main',
		appType: 'SERVER',
		rootDirectory: '',
		dockerfilePath: '',
		port: '' as any,
		buildCommand: '',
		outputDir: '',
		envVars: []
	});

	let loading = $state(false);
	let loadingRepos = $state(false);
	let repos = $state<Repository[]>([]);
	let selectedRepoUrl = $state<string>('');
	let manualRepoEntry = $state(false);
	let errors = $state<Record<string, string>>({});
	let installationUrl = $state<string | null>(null);

	onMount(async () => {
		await redirectIfAnonymous();
		const token = getAccessToken();
		if (token) {
			await fetchRepos(token);
		}
	});

	async function fetchRepos(token: string) {
		loadingRepos = true;
		installationUrl = null;
		try {
			repos = await getRepositories(token);
		} catch (err) {
			console.error('Failed to fetch repositories:', err);
			if (err instanceof ApiError) {
				const detail = err.detail as ApiProblemDetail;
				if (detail && detail.installationUrl) {
					installationUrl = detail.installationUrl;
					toast.error(detail.detail || 'GitHub App installation required to list repositories.');
				} else {
					toast.error(err.message || 'Failed to fetch GitHub repositories');
				}
			} else {
				toast.error('An unexpected error occurred while fetching repositories.');
			}
		} finally {
			loadingRepos = false;
		}
	}

	$effect(() => {
		if (selectedRepoUrl) {
			const repo = repos.find((r) => r.repoUrl === selectedRepoUrl);
			if (repo) {
				form.repoUrl = repo.repoUrl || '';
				form.branch = repo.branch || 'main';
				// Pre-fill app name from repo name if empty
				if (!form.appName && repo.repoUrl) {
					const parts = repo.repoUrl.split('/');
					form.appName = parts[parts.length - 1];
				}
			}
		}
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
		errors = {};

		const result = createAppSchema.safeParse(form);
		if (!result.success) {
			result.error.issues.forEach((issue) => {
				if (issue.path.length > 0) {
					errors[issue.path.join('.')] = issue.message;
				}
			});
			loading = false;
			toast.error('Please fix the errors in the form');
			return;
		}

		const token = getAccessToken();
		if (!token) {
			loading = false;
			await goto(resolve('/login'));
			return;
		}

		try {
			const data = result.data;
			const response = await createApp(token, {
				appName: data.appName,
				repoUrl: data.repoUrl,
				branch: data.branch,
				appType: data.appType,
				rootDirectory: data.rootDirectory,
				dockerfilePath: data.appType === 'SERVER' ? data.dockerfilePath : undefined,
				envVars: data.envVars,
				port: data.appType === 'SERVER' ? Number(data.port) : undefined,
				buildCommand: data.appType === 'STATIC' ? data.buildCommand : undefined,
				outputDir: data.appType === 'STATIC' ? data.outputDir : undefined
			});
			toast.success(
				`App created. Initial deployment: ${getStatusLabel(response.deployment.initialStatus)}`
			);
			await goto(resolve('/apps/[id]', { id: String(response.app.id) }));
		} catch (err) {
			if (err instanceof ApiError) {
				const detail = err.detail as ApiProblemDetail;
				if (detail && detail.installationUrl) {
					installationUrl = detail.installationUrl;
					toast.error(detail.detail || 'GitHub App installation required');
				} else {
					toast.error(err.message);
					if (detail && detail.fieldErrors) {
						errors = detail.fieldErrors;
					}
				}
			} else {
				toast.error('Failed to create app');
			}
		} finally {
			loading = false;
		}
	};

	function getRepoDisplayName(url: string | undefined): string {
		if (!url) return 'Select a repository';
		return url.replace('https://github.com/', '');
	}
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

	{#if installationUrl}
		<div class="mb-6 rounded-lg border border-primary/50 bg-primary/10 p-4 backdrop-blur-sm">
			<div class="flex items-start gap-3">
				<AlertCircle class="mt-0.5 h-5 w-5 text-primary" />
				<div class="flex-1">
					<h4 class="font-semibold text-primary">GitHub App Installation Required</h4>
					<p class="mt-1 text-sm text-muted-foreground">
						To deploy from GitHub repositories, you need to install or authorize our GitHub App for
						your account or organization.
					</p>
					<div class="mt-4 flex gap-3">
						<Button href={installationUrl} class="h-9 gap-2">
							Install GitHub App
							<Plus class="h-4 w-4" />
						</Button>
					</div>
				</div>
			</div>
		</div>
	{/if}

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
							placeholder="my-application"
							bind:value={form.appName}
							disabled={loading}
							class={errors.appName ? 'border-destructive' : ''}
						/>
						{#if errors.appName}
							<p class="flex items-center gap-1 text-xs text-destructive">
								<AlertCircle class="h-3 w-3" />
								{errors.appName}
							</p>
						{/if}
					</div>

					<div class="space-y-2">
						<Label for="rootDirectory" class="text-sm font-medium">Root Directory</Label>
						<Input
							id="rootDirectory"
							placeholder="."
							bind:value={form.rootDirectory}
							disabled={loading}
							class={errors.rootDirectory ? 'border-destructive' : ''}
						/>
						{#if errors.rootDirectory}
							<p class="flex items-center gap-1 text-xs text-destructive">
								<AlertCircle class="h-3 w-3" />
								{errors.rootDirectory}
							</p>
						{/if}
						<p class="text-xs text-muted-foreground/80">
							The root directory of your application within the repository.
						</p>
					</div>

					<div class="grid grid-cols-1 gap-6 sm:grid-cols-2">
						<div class="space-y-2">
							<div class="flex items-center justify-between">
								<Label for="repoUrl" class="text-sm font-medium">GitHub Repository</Label>
								<button
									type="button"
									onclick={() => (manualRepoEntry = !manualRepoEntry)}
									class="text-xs text-primary hover:underline"
								>
									{manualRepoEntry ? 'Use selection' : 'Enter manually'}
								</button>
							</div>

							{#if !manualRepoEntry}
								<Root type="single" bind:value={selectedRepoUrl}>
									<SelectTrigger id="repoUrl" class="w-full">
										<span class="truncate">
											{loadingRepos
												? 'Loading repositories...'
												: getRepoDisplayName(selectedRepoUrl)}
										</span>
										{#if loadingRepos}
											<Loader2 class="ml-8 h-4 w-4 animate-spin" />
										{/if}
									</SelectTrigger>
									<SelectContent class="max-h-80 w-(--bits-select-anchor-width) overflow-y-auto">
										{#if repos.length === 0 && !loadingRepos}
											<div class="px-2 py-4 text-center text-sm text-muted-foreground">
												No repositories found. Ensure GitHub App is installed.
											</div>
										{:else}
											{#each repos as repo, i (repo.repoUrl || '')}
												{#if i > 0}
													<div class="mx-2 border-t border-border/40"></div>
												{/if}
												<SelectItem
													value={repo.repoUrl || ''}
													class="cursor-pointer px-6 py-3 text-base focus:bg-accent focus:text-accent-foreground"
												>
													<div class="flex items-center gap-3">
														<svg
															role="img"
															viewBox="0 0 24 24"
															xmlns="http://www.w3.org/2000/svg"
															class="h-5 w-5 fill-current text-muted-foreground"
														>
															<path
																d="M12 .297c-6.63 0-12 5.373-12 12 0 5.303 3.438 9.8 8.205 11.385.6.113.82-.258.82-.577 0-.285-.01-1.04-.015-2.04-3.338.724-4.042-1.61-4.042-1.61C4.422 18.07 3.633 17.7 3.633 17.7c-1.087-.744.084-.729.084-.729 1.205.084 1.838 1.236 1.838 1.236 1.07 1.835 2.809 1.305 3.495.998.108-.776.417-1.305.76-1.605-2.665-.3-5.466-1.332-5.466-5.93 0-1.31.465-2.38 1.235-3.22-.135-.303-.54-1.523.105-3.176 0 0 1.005-.322 3.3 1.23.96-.267 1.98-.399 3-.405 1.02.006 2.04.138 3 .405 2.28-1.552 3.285-1.23 3.285-1.23.645 1.653.24 2.873.12 3.176.765.84 1.23 1.91 1.23 3.22 0 4.61-2.805 5.625-5.475 5.92.42.36.81 1.096.81 2.22 0 1.606-.015 2.896-.015 3.286 0 .315.21.69.825.57C20.565 22.092 24 17.592 24 12.297c0-6.627-5.373-12-12-12"
															/>
														</svg>
														<span class="truncate">{getRepoDisplayName(repo.repoUrl)}</span>
													</div>
												</SelectItem>
											{/each}
										{/if}
									</SelectContent>
								</Root>
							{:else}
								<div class="space-y-4">
									<Input
										id="repoUrl"
										placeholder="https://github.com/org/repo"
										bind:value={form.repoUrl}
										disabled={loading}
										class={errors.repoUrl ? 'border-destructive' : ''}
									/>
									<div class="space-y-2">
										<Label for="branch" class="text-sm font-medium">Branch</Label>
										<Input
											id="branch"
											placeholder="main"
											bind:value={form.branch}
											disabled={loading}
											class={errors.branch ? 'border-destructive' : ''}
										/>
										{#if errors.branch}
											<p class="flex items-center gap-1 text-xs text-destructive">
												<AlertCircle class="h-3 w-3" />
												{errors.branch}
											</p>
										{/if}
									</div>
								</div>
							{/if}
							{#if errors.repoUrl}
								<p class="flex items-center gap-1 text-xs text-destructive">
									<AlertCircle class="h-3 w-3" />
									{errors.repoUrl}
								</p>
							{/if}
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
							<p class="text-xs text-muted-foreground/80">
								{#if form.appType === 'SERVER'}
									Requires a Dockerfile. Ideal for Next.js SSR, Express, Java, Go, and Python.
								{:else}
									Builds and serves static assets. Ideal for Vite, React, Vue, and vanilla JS.
								{/if}
							</p>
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
							<Label for="dockerfilePath" class="text-sm font-medium">Dockerfile Path</Label>
							<Input
								id="dockerfilePath"
								placeholder="Dockerfile"
								bind:value={form.dockerfilePath}
								disabled={loading}
								class={errors.dockerfilePath ? 'border-destructive' : ''}
							/>
							{#if errors.dockerfilePath}
								<p class="flex items-center gap-1 text-xs text-destructive">
									<AlertCircle class="h-3 w-3" />
									{errors.dockerfilePath}
								</p>
							{/if}
							<p class="text-xs text-muted-foreground/80">
								The path to your Dockerfile relative to the root directory.
							</p>
						</div>

						<div class="space-y-2">
							<Label for="port" class="text-sm font-medium">Port</Label>
							<Input
								id="port"
								type="text"
								inputmode="numeric"
								pattern="[0-9]*"
								placeholder="3000"
								bind:value={form.port}
								disabled={loading}
								class={errors.port ? 'border-destructive' : ''}
							/>
							{#if errors.port}
								<p class="flex items-center gap-1 text-xs text-destructive">
									<AlertCircle class="h-3 w-3" />
									{errors.port}
								</p>
							{/if}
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
								disabled={loading}
								class={errors.buildCommand ? 'border-destructive' : ''}
							/>
							{#if errors.buildCommand}
								<p class="flex items-center gap-1 text-xs text-destructive">
									<AlertCircle class="h-3 w-3" />
									{errors.buildCommand}
								</p>
							{/if}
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
								disabled={loading}
								class={errors.outputDir ? 'border-destructive' : ''}
							/>
							{#if errors.outputDir}
								<p class="flex items-center gap-1 text-xs text-destructive">
									<AlertCircle class="h-3 w-3" />
									{errors.outputDir}
								</p>
							{/if}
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
											class={errors[`envVars.${index}.name`] ? 'border-destructive' : ''}
										/>
										{#if errors[`envVars.${index}.name`]}
											<p class="flex items-center gap-1 text-[10px] text-destructive">
												{errors[`envVars.${index}.name`]}
											</p>
										{/if}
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
					<Button type="submit" disabled={loading} class="h-10 flex-1">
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
