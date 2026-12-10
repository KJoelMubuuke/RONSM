// Use cases: the signed-in user's own account.
// Port `api`: accounts/infrastructure/accounts-api.js. Port `session`: shared/session.js.

export function createProfile({ api, session }) {
  return {
    /** FR-004 */
    load: () => api.profile(),

    /** FR-004 */
    changeDisplayName: name => api.changeDisplayName(name.trim()),

    /** FR-005, FR-006: what a student can choose from, the levels and subjects of the curriculum. */
    async choices() {
      const [levels, subjects] = await Promise.all([api.levels(), api.subjects()]);
      return { levels, subjects };
    },

    /** FR-005 */
    chooseLevel: educationLevelId => api.selectEducationLevel(educationLevelId),

    /** FR-006: an empty list clears the preferred subjects. */
    chooseSubjects: subjectIds => api.selectPreferredSubjects(subjectIds),

    /** FR-008: the API closes the account and ends its sessions at once. */
    async requestAccountDeletion() {
      await api.requestAccountDeletion();
      session.clear();
    },
  };
}

/** The letters shown in the avatar circle. */
export function initials({ displayName, contact }) {
  const words = (displayName ?? '').trim().split(/\s+/).filter(Boolean);
  if (words.length === 0) return (contact ?? '').trim().charAt(0).toUpperCase();
  return words.slice(0, 2).map(word => word.charAt(0).toUpperCase()).join('');
}
