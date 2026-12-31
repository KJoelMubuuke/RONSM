// Screens: sign in (student and staff), registration, forgotten password.
import { bindPasswordReveal, onSubmit } from '../../shared/ui/forms.js';
import { SCREENS, homeFor, signInFor } from '../../shared/ui/screens.js';

/** FR-002 */
export function bindSignIn(form, { authentication, navigate, document }) {
  bindPasswordReveal(form);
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

/** FR-003; A-49: the link in the email gives the code, so it is filled in. */
export function bindPasswordReset(form, { authentication, navigate, document, code }) {
  const field = form.querySelector('[name=code]');
  if (code && field) field.value = code;
  onSubmit(form, async ({ code, newPassword, confirmation }) => {
    await authentication.resetPassword({ code, newPassword, confirmation });
    navigate(SCREENS.studentLogin);
  }, document);
}

/** SRS 7.3, A-40: every session ends with the change, so the user signs in again on their own sign-in page. */
export function bindChangePassword(form, { authentication, navigate, document }) {
  onSubmit(form, async ({ currentPassword, newPassword, confirmation }) => {
    const role = await authentication.changePassword({ currentPassword, newPassword, confirmation });
    navigate(signInFor(role === 'STUDENT' ? 'signed-in' : 'staff'));
  }, document);
}
