// Screens: My Account, Edit Profile, Student Profile Setup, Administrator Profile.
import { onSubmit, showMessage } from '../../shared/ui/forms.js';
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

/** FR-008, A-11: the student is told what is lost and that signing in within 30 days keeps the account. */
export function bindDeletionRequest(button, { profile, navigate, confirm, alert }) {
  button.addEventListener('click', async () => {
    if (!confirm('Delete your account? You will lose your progress, your saved items and the guides you bought. '
      + 'You are signed out now, and the account is deleted after 30 days. Sign in before then to keep it.')) return;
    try {
      await profile.requestAccountDeletion();
      alert('Your account will be deleted in 30 days. Changed your mind? Sign in before then and it stays.');
      navigate(SCREENS.studentLogin);
    } catch (error) {
      alert(error.message);
    }
  });
}

function option(document, value, text) {
  const element = document.createElement('option');
  element.value = value;
  element.textContent = text;
  return element;
}

/** FR-004, FR-005: the class list comes from the curriculum; a class is saved only when it changed. */
export function bindEditProfile(form, { profile, current, choices, navigate, document }) {
  form.querySelector('[name=displayName]').value = current.displayName ?? '';
  const level = form.querySelector('[name=educationLevelId]');
  level.replaceChildren(
    ...(current.educationLevelId ? [] : [option(document, '', 'Choose your class')]),
    ...choices.levels.map(each => option(document, each.id, `${each.name} (${each.code})`)));
  level.value = current.educationLevelId ?? '';

  onSubmit(form, async ({ displayName, educationLevelId }) => {
    await profile.changeDisplayName(displayName);
    if (educationLevelId && educationLevelId !== current.educationLevelId) await profile.chooseLevel(educationLevelId);
    navigate(SCREENS.myAccount);
  }, document);
}

const CHOICE = 'flex items-center gap-2 p-gutter-sm rounded border border-outline-subtle hover:border-secondary-blue '
  + 'has-[:checked]:border-primary has-[:checked]:bg-surface-blue-tint cursor-pointer';

/** One label with its radio button or checkbox. Text only: nothing from the API is read as HTML. */
function choice(document, { type, name, value, text, checked }) {
  const input = document.createElement('input');
  input.setAttribute('type', type);
  input.setAttribute('name', name);
  input.value = value;
  input.checked = checked;
  input.className = type === 'checkbox' ? 'rounded text-primary' : 'text-primary';
  const span = document.createElement('span');
  span.className = 'font-label text-label-md';
  span.textContent = text;
  const label = document.createElement('label');
  label.className = CHOICE;
  label.append(input, span);
  return label;
}

/** FR-005, FR-006: the levels and subjects come from the curriculum; the student's current choices are ticked. */
export function bindProfileSetup(form, { profile, choices, current, navigate, document }) {
  const subjectIds = new Set(current.preferredSubjectIds ?? []);
  form.querySelector('[data-list=levels]').replaceChildren(...choices.levels.map(level => choice(document, {
    type: 'radio', name: 'level', value: level.id, text: `${level.name} (${level.code})`,
    checked: level.id === current.educationLevelId,
  })));
  form.querySelector('[data-list=subjects]').replaceChildren(...choices.subjects.map(subject => choice(document, {
    type: 'checkbox', name: 'subject', value: subject.id, text: subject.name, checked: subjectIds.has(subject.id),
  })));

  onSubmit(form, async () => {
    const level = [...form.querySelectorAll('[name=level]')].find(radio => radio.checked);
    if (!level) {
      showMessage(form, 'Choose your class.', document);
      return;
    }
    await profile.chooseLevel(level.value);
    const subjects = [...form.querySelectorAll('[name=subject]')].filter(box => box.checked);
    await profile.chooseSubjects(subjects.map(box => box.value));
    navigate(SCREENS.studentDashboard);
  }, document);
}
