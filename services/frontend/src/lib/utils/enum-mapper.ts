export const getAppTypeLabel = (type?: string) => {
	if (!type) return 'Unknown';
	const map: Record<string, string> = {
		SERVER: 'Server',
		STATIC: 'Static'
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
		INITIAL: 'Initial',
		MANUAL: 'Manual',
		PUSH: 'Git Push',
		ROLLBACK: 'Rollback'
	};
	return map[trigger.toUpperCase()] || trigger;
};
