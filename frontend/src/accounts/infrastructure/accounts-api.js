// Adapter: the accounts endpoints of the REST API (rest-api/README.md), behind the port the use cases call.

/** @param http shared/http.js */
export function createAccountsApi(http) {
  return {
    register: (contact, password) => http.post('/api/auth/register', { contact, password }),
    signIn: (contact, password) => http.post('/api/auth/sign-in', { contact, password }),
    currentUser: () => http.get('/api/auth/session'),
    signOut: () => http.post('/api/auth/sign-out'),
    requestPasswordReset: contact => http.post('/api/auth/password-reset', { contact }),
    confirmPasswordReset: (code, newPassword) => http.post('/api/auth/password-reset/confirm', { code, newPassword }),
    profile: () => http.get('/api/me'),
    changeDisplayName: displayName => http.put('/api/me/display-name', { displayName }),
    requestAccountDeletion: () => http.delete('/api/me'),
    deletionRequests: () => http.get('/api/admin/deletion-requests'),
    assignRole: (userId, role) => http.put(`/api/admin/users/${encodeURIComponent(userId)}/role`, { role }),
    levels: () => http.get('/api/curriculum/levels'),
    subjects: () => http.get('/api/curriculum/subjects'),
    selectEducationLevel: educationLevelId => http.put('/api/me/education-level', { educationLevelId }),
    selectPreferredSubjects: subjectIds => http.put('/api/me/preferred-subjects', { subjectIds }),
  };
}
