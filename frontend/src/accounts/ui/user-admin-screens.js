// Screen: User Management (administrators).
import { onSubmit, showMessage } from '../../shared/ui/forms.js';
import { address, element, found, notAvailable, say } from '../../shared/ui/elements.js';

const USER_DETAILS = '/accounts/pages/admin-user-details/UserDetails.html';

/** FR-008: one row per account waiting for deletion. Text only: nothing from the API is read as HTML. */
export function showDeletionRequests(rows, accounts, document) {
  const cell = text => {
    const td = document.createElement('td');
    td.className = 'px-4 py-3 font-body text-body-md text-on-surface';
    td.textContent = text;
    return td;
  };
  const tr = (...cells) => {
    const row = document.createElement('tr');
    row.className = 'border-t border-outline-subtle';
    row.append(...cells);
    return row;
  };
  if (accounts.length === 0) {
    const empty = cell('No account is waiting to be deleted.');
    empty.setAttribute('colspan', '4');
    rows.replaceChildren(tr(empty));
    return;
  }
  rows.replaceChildren(...accounts.map(account =>
    tr(cell(account.displayName || '—'), cell(account.contact), cell(account.role), cell(account.userId))));
}

/** FR-009 */
export function bindRoleChange(form, { userAdmin, document }) {
  onSubmit(form, async ({ userId, role }) => {
    await userAdmin.assignRole(userId, role);
    showMessage(form, `Saved: the user now has the role ${role}. It applies from their next request.`, document, 'success');
  }, document);
}

/** FR-009, SRS 14.1: one row per user (name, contact, role, status), leading to their details. Text only. */
export function showUsers(rows, users, document) {
  const cell = (...content) => {
    const td = element(document, 'td', 'px-4 py-3 font-body text-body-md text-on-surface');
    td.append(...content);
    return td;
  };
  if (users.length === 0) {
    const empty = cell('No users yet.');
    empty.setAttribute('colspan', '4');
    const row = element(document, 'tr');
    row.append(empty);
    rows.replaceChildren(row);
    return;
  }
  rows.replaceChildren(...users.map(user => {
    const name = element(document, 'a', 'text-primary hover:underline', user.name);
    name.setAttribute('href', address(USER_DETAILS, { id: user.userId }));
    const row = element(document, 'tr', 'border-t border-outline-subtle');
    row.append(cell(name), cell(user.contact), cell(user.roleName), cell(user.statusName));
    return row;
  }));
}

/** FR-009, SRS 14.1: who a user is, and their role, changed from here. */
export async function bindUserDetails(view, { userAdmin, id, document }) {
  const user = id ? await found(() => userAdmin.user(id)) : null;
  if (!user) return say(view, document, notAvailable('user'));
  const slot = name => view.querySelector(`[data-user=${name}]`);
  for (const [name, value] of [['name', user.name], ['contact', user.contact], ['status', user.statusName], ['id', user.userId]]) {
    if (slot(name)) slot(name).textContent = value;
  }
  const form = view.querySelector('form[data-form=user-role]');
  form.querySelector('[name=role]').value = user.role;
  onSubmit(form, async ({ role }) => {
    await userAdmin.assignRole(user.userId, role);
    showMessage(form, 'Saved: the new role applies from the user\'s next request.', document, 'success');
  }, document);
  return undefined;
}
