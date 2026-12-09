// Screen: User Management (administrators).
import { onSubmit, showMessage } from '../../shared/ui/forms.js';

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
