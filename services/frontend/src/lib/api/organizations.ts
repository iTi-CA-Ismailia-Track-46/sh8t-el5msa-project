import { ApiError } from './error';

export interface OrganizationMember {
	id: number;
	userId: number;
	username: string;
	githubUsername?: string;
	githubAvatarUrl?: string;
	admin: boolean;
	joinedAt: string;
}

export interface Organization {
	id: number;
	name: string;
	createdByUserId: number;
	createdByUsername: string;
	isAdmin: boolean;
	members: OrganizationMember[];
	createdAt: string;
	updatedAt: string;
}

export interface OrganizationListItem {
	id: number;
	name: string;
	createdByUserId: number;
	createdByUsername: string;
	isAdmin: boolean;
	memberCount: number;
	appCount: number;
	databaseCount: number;
	createdAt: string;
}

export const getOrganizations = async (): Promise<OrganizationListItem[]> => {
	const res = await fetch('/api/organizations');
	if (!res.ok) {
		const err = await res.json().catch(() => ({}));
		throw new ApiError(res.status, err);
	}
	return res.json();
};

export const createOrganization = async (name: string): Promise<Organization> => {
	const res = await fetch('/api/organizations', {
		method: 'POST',
		headers: { 'content-type': 'application/json' },
		body: JSON.stringify({ name })
	});
	if (!res.ok) {
		const err = await res.json().catch(() => ({}));
		throw new ApiError(res.status, err);
	}
	return res.json();
};

export const getOrganization = async (id: number): Promise<Organization> => {
	const res = await fetch(`/api/organizations/${id}`);
	if (!res.ok) {
		const err = await res.json().catch(() => ({}));
		throw new ApiError(res.status, err);
	}
	return res.json();
};

export const addOrganizationMember = async (
	orgId: number,
	username: string
): Promise<OrganizationMember> => {
	const res = await fetch(`/api/organizations/${orgId}/members`, {
		method: 'POST',
		headers: { 'content-type': 'application/json' },
		body: JSON.stringify({ username })
	});
	if (!res.ok) {
		const err = await res.json().catch(() => ({}));
		throw new ApiError(res.status, err);
	}
	return res.json();
};

export const removeOrganizationMember = async (
	orgId: number,
	userId: number
): Promise<void> => {
	const res = await fetch(`/api/organizations/${orgId}/members/${userId}`, {
		method: 'DELETE'
	});
	if (!res.ok) {
		const err = await res.json().catch(() => ({}));
		throw new ApiError(res.status, err);
	}
};

export const deleteOrganization = async (id: number): Promise<void> => {
	const res = await fetch(`/api/organizations/${id}`, {
		method: 'DELETE'
	});
	if (!res.ok) {
		const err = await res.json().catch(() => ({}));
		throw new ApiError(res.status, err);
	}
};

export const updateOrganizationMemberRole = async (
	orgId: number,
	userId: number,
	admin: boolean
): Promise<OrganizationMember> => {
	const res = await fetch(`/api/organizations/${orgId}/members/${userId}`, {
		method: 'PATCH',
		headers: { 'content-type': 'application/json' },
		body: JSON.stringify({ admin })
	});
	if (!res.ok) {
		const err = await res.json().catch(() => ({}));
		throw new ApiError(res.status, err);
	}
	return res.json();
};
