export type Role = 'SUPER_ADMIN' | 'ORG_ADMIN' | 'FINOPS_MANAGER' | 'ENGINEERING_MANAGER' | 'DEPARTMENT_LEAD' | 'PROJECT_OWNER' | 'ANALYST' | 'VIEWER'
export type AuthState = { accessToken: string; refreshToken: string; userId: string; email: string; fullName: string; organizations: { organizationId: string; organizationName: string; slug: string; role: Role }[]; activeOrganizationId?: string }
