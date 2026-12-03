export type Role = 'USER' | 'MANAGER' | 'ADMIN';

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresAt: string;
  userId: string;
  email: string;
  displayName: string;
  organizationId: string;
  organizationName: string;
  role: Role;
}

export interface OrganizationMembershipSummary {
  organizationId: string;
  organizationName: string;
  organizationSlug: string;
  role: Role;
}

export interface UserProfileResponse {
  userId: string;
  email: string;
  displayName: string;
  activeOrganizationId: string;
  activeRole: Role;
  memberships: OrganizationMembershipSummary[];
}

export interface LoginRequest {
  email: string;
  password: string;
  organizationId?: string;
}

export interface RegisterRequest {
  email: string;
  password: string;
  displayName: string;
  organizationName: string;
  organizationSlug: string;
  defaultCountryCode?: string;
  defaultCurrencyCode?: string;
  businessTimezone?: string;
}
