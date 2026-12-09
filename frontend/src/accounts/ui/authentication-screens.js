// Screens: sign in (student and staff), registration, forgotten password.
import { onSubmit } from '../../shared/ui/forms.js';
import { SCREENS, homeFor } from '../../shared/ui/screens.js';

/** FR-002 */
export function bindSignIn(form, { authentication, navigate, document }) {
  onSubmit(form, async ({ contact, password }) => {
    const { role } = await authentication.signIn(contact, password);
    navigate(homeFor(role));
  }, document);
}

/** FR-001, FR-004 */
export function bindRegistration(form, { authentication, navigate, document }) {
  onSubmit(form, async ({ displayName, contact, password }) => {
    await authentication.register({ displayName, contact, password });
    navigate(SCREENS.profileSetup);
  }, document);
}

/** FR-003 */
export function bindResetRequest(form, { authentication, navigate, document }) {
  onSubmit(form, async ({ contact }) => {
    await authentication.requestPasswordReset(contact);
    navigate(SCREENS.resetPassword);
  }, document);
}

/** FR-003 */
export function bindPasswordReset(form, { authentication, navigate, document }) {
  onSubmit(form, async ({ code, newPassword, confirmation }) => {
    await authentication.resetPassword({ code, newPassword, confirmation });
    navigate(SCREENS.studentLogin);
  }, document);
}
