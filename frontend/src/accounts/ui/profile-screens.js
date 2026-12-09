// Screens: My Account, Edit Profile, Administrator Profile.
import { onSubmit } from '../../shared/ui/forms.js';
import { SCREENS } from '../../shared/ui/screens.js';
import { initials } from '../application/profile.js';

const ROLE_NAMES = { STUDENT: 'Student', CONTENT_CREATOR: 'Content creator', ADMINISTRATOR: 'Administrator' };

/** FR-004: fills every [data-field] of the screen. Text only: nothing from the API is read as HTML. */
export function showAccount(document, profile) {
  const values = {
    displayName: profile.displayName || profile.contact,
    contact: profile.contact,
    role: ROLE_NAMES[profile.role] ?? profile.role,
    initials: initials(profile),
  };
  for (const [field, value] of Object.entries(values)) {
    for (const element of document.querySelectorAll(`[data-field=${field}]`)) element.textContent = value ?? '';
  }
}

/** FR-007 */
export function bindSignOut(link, { authentication, navigate, home }) {
  link.addEventListener('click', async event => {
    event.preventDefault();
    await authentication.signOut();
    navigate(home);
  });
}

/** FR-008 */
export function bindDeletionRequest(button, { profile, navigate, confirm, alert }) {
  button.addEventListener('click', async () => {
    if (!confirm('Close your account? You are signed out at once, and an administrator then deletes your data.')) return;
    try {
      await profile.requestAccountDeletion();
      navigate(SCREENS.studentLogin);
    } catch (error) {
      alert(error.message);
    }
  });
}

/** FR-004 */
export function bindEditProfile(form, { profile, current, navigate, document }) {
  form.querySelector('[name=displayName]').value = current.displayName ?? '';
  onSubmit(form, async ({ displayName }) => {
    await profile.changeDisplayName(displayName);
    navigate(SCREENS.myAccount);
  }, document);
}
