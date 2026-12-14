// Use cases: administrators managing other users' accounts.
// Port `api`: accounts/infrastructure/accounts-api.js.

/** FR-009: the roles of shared-kernel Role, in the same order. */
export const ROLES = Object.freeze(['STUDENT', 'CONTENT_CREATOR', 'ADMINISTRATOR']);

const ROLE_NAMES = { STUDENT: 'Student', CONTENT_CREATOR: 'Content creator', ADMINISTRATOR: 'Administrator' };
const STATUS_NAMES = { ACTIVE: 'Active', DELETION_REQUESTED: 'Deletion requested' };

/** A profile as the user screens show it. */
const described = profile => ({
  ...profile,
  name: profile.displayName || '—',
  roleName: ROLE_NAMES[profile.role] ?? profile.role,
  statusName: STATUS_NAMES[profile.status] ?? profile.status,
});

export function createUserAdmin({ api }) {
  return {
    /** FR-008, A-11 */
    deletionRequests: () => api.deletionRequests(),

    /** FR-009, SRS 14.1: every user, with their role and status in words */
    users: async () => (await api.users()).map(described),
    user: async userId => described(await api.user(userId)),
    /** FR-009 */
    assignRole: (userId, role) => api.assignRole(userId.trim(), role),
  };
}
