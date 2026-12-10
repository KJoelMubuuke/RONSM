// Use cases: administrators managing other users' accounts.
// Port `api`: accounts/infrastructure/accounts-api.js.

/** FR-009: the roles of shared-kernel Role, in the same order. */
export const ROLES = Object.freeze(['STUDENT', 'CONTENT_CREATOR', 'ADMINISTRATOR']);

export function createUserAdmin({ api }) {
  return {
    /** FR-008, A-11 */
    deletionRequests: () => api.deletionRequests(),

    /** FR-009 */
    assignRole: (userId, role) => api.assignRole(userId.trim(), role),
  };
}
