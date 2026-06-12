export const getAppTypeLabel = (type?: string) => {
	if (!type) return 'Unknown';
	const map: Record<string, string> = {
		SERVER: 'Server',
		STATIC: 'Static',
		DOCKER_IMAGE: 'Docker Image'
	};
	return map[type.toUpperCase()] || type;
};

export const getStatusLabel = (status?: string) => {
	if (!status) return 'Unknown';
	const map: Record<string, string> = {
		PENDING: 'Pending',
		BUILDING: 'Building',
		DEPLOYING: 'Deploying',
		RUNNING: 'Running',
		FAILED: 'Failed',
		STOPPED: 'Stopped',
		SUCCESS: 'Success',
		COMPLETED: 'Completed',
		ERROR: 'Error'
	};
	return map[status.toUpperCase()] || status;
};

export const getTriggerLabel = (trigger?: string) => {
	if (!trigger) return 'Unknown';
	const map: Record<string, string> = {
		CONFIG_CHANGE: 'Config Reload',
		CONFIG_RELOAD: 'Config Reload',
		INITIAL: 'Initial',
		MANUAL: 'Manual',
		PUSH: 'Git Push',
		ROLLBACK: 'Rollback'
	};
	return map[trigger.toUpperCase()] || trigger;
};

export const getTriggerStyles = (trigger?: string) => {
	const lower = trigger?.toLowerCase() || '';
	if (lower.includes('config')) {
		return 'bg-indigo-500/10 text-indigo-600 border-indigo-500/20';
	}
	if (lower.includes('push')) {
		return 'bg-sky-500/10 text-sky-600 border-sky-500/20';
	}
	if (lower.includes('rollback')) {
		return 'bg-rose-500/10 text-rose-600 border-rose-500/20';
	}
	if (lower.includes('manual')) {
		return 'bg-amber-500/10 text-amber-600 border-amber-500/20';
	}
	return 'bg-muted text-muted-foreground border-border';
};

export const getStatusStyles = (status: string) => {
	const lower = status?.toLowerCase() || '';
	if (lower.includes('success') || lower.includes('running')) {
		return 'bg-emerald-500/10 text-emerald-600 border-emerald-500/20';
	}
	if (lower.includes('failed') || lower.includes('error')) {
		return 'bg-rose-500/10 text-rose-600 border-rose-500/20';
	}
	if (lower.includes('pending') || lower.includes('building') || lower.includes('deploying')) {
		return 'bg-blue-500/10 text-blue-600 border-blue-500/20';
	}
	return 'bg-muted text-muted-foreground border-border';
};
