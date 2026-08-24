import { getOrganizations, type OrganizationListItem } from '$lib/api/organizations';

class WorkspaceState {
	organizations = $state<OrganizationListItem[]>([]);
	activeOrgId = $state<number | null>(null);
	isLoading = $state(false);

	get currentOrg(): OrganizationListItem | null {
		if (this.activeOrgId === null) return null;
		return this.organizations.find((o) => o.id === this.activeOrgId) ?? null;
	}

	get isPersonal(): boolean {
		return this.activeOrgId === null;
	}

	async loadOrganizations() {
		this.isLoading = true;
		try {
			this.organizations = await getOrganizations();
			if (typeof localStorage !== 'undefined') {
				const saved = localStorage.getItem('active_workspace_id');
				if (saved && saved !== 'personal') {
					const id = parseInt(saved);
					if (this.organizations.some((o) => o.id === id)) {
						this.activeOrgId = id;
					} else {
						this.activeOrgId = null;
					}
				}
			}
		} catch {
			this.organizations = [];
		} finally {
			this.isLoading = false;
		}
	}

	setWorkspace(orgId: number | null) {
		this.activeOrgId = orgId;
		if (typeof localStorage !== 'undefined') {
			if (orgId === null) {
				localStorage.setItem('active_workspace_id', 'personal');
			} else {
				localStorage.setItem('active_workspace_id', orgId.toString());
			}
		}
	}
}

export const workspace = new WorkspaceState();
