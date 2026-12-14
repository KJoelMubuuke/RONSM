// Use cases: signing up, in and out, and resetting a forgotten password.
// Port `api`: accounts/infrastructure/accounts-api.js. Port `session`: shared/session.js.
import { InputError } from '../../shared/errors.js';

export function createAuthentication({ api, session }) {
  async function signIn(contact, password) {
    const signedIn = await api.signIn(contact.trim(), password);
    session.save(signedIn);
    return signedIn;
  }

  return {
    /** FR-002 */
    signIn,

    /** FR-001, then FR-004 for the name typed on the registration screen. */
    async register({ displayName, contact, password }) {
      await api.register(contact.trim(), password);
      const signedIn = await signIn(contact, password);
      const name = displayName?.trim();
      if (name) await api.changeDisplayName(name);
      return signedIn;
    },

    /** FR-003 */
    requestPasswordReset(contact) {
      return api.requestPasswordReset(contact.trim());
    },

    /** FR-003 */
    async resetPassword({ code, newPassword, confirmation }) {
      if (newPassword !== confirmation) throw new InputError('The two new passwords are not the same.');
      await api.confirmPasswordReset(code.trim(), newPassword);
    },

    /**
     * SRS 7.3, A-40: changes the password with the current one. The API ends every session, so the one kept here is
     * forgotten too. Gives the role, so the screen knows which sign-in page to show.
     */
    async changePassword({ currentPassword, newPassword, confirmation }) {
      if (newPassword !== confirmation) throw new InputError('The two new passwords are not the same.');
      const role = session.current()?.role ?? null;
      await api.changePassword(currentPassword, newPassword);
      session.clear();
      return role;
    },

    /** FR-007 */
    async signOut() {
      if (!session.current()) return;
      try {
        await api.signOut();
      } catch (error) {
        if (error.status !== 401) throw error;
      } finally {
        session.clear();
      }
    },

    /** FR-002: who the API says the kept session belongs to, or null when no one is signed in. */
    async currentUser() {
      if (!session.current()) return null;
      try {
        return await api.currentUser();
      } catch (error) {
        if (error.status !== 401) throw error;
        session.clear();
        return null;
      }
    },
  };
}
