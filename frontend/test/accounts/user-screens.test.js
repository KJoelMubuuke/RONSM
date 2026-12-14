import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindChangePassword } from '../../src/accounts/ui/authentication-screens.js';
import { bindUserDetails, showUsers } from '../../src/accounts/ui/user-admin-screens.js';
import { SCREENS } from '../../src/shared/ui/screens.js';
import { el, fakeDocument, recordingNavigate } from '../dom.js';
import { apiError } from '../fakes.js';

const DETAILS = '/accounts/pages/admin-user-details/UserDetails.html';
const input = (name, value = '') => el('input', { name, value });

test('SRS 7.3, A-40: after changing their password a student signs in again; staff go to the staff sign-in', async () => {
  for (const [role, page] of [['STUDENT', SCREENS.studentLogin], ['ADMINISTRATOR', SCREENS.adminLogin]]) {
    const form = el('form', {}, input('currentPassword', 'old-secret'), input('newPassword', 'a-new-secret'), input('confirmation', 'a-new-secret'));
    const calls = [];
    const { navigate, visited } = recordingNavigate();
    bindChangePassword(form, { authentication: { changePassword: async values => { calls.push(values); return role; } }, navigate, document: fakeDocument(form) });

    await form.fire('submit');

    assert.deepEqual(calls, [{ currentPassword: 'old-secret', newPassword: 'a-new-secret', confirmation: 'a-new-secret' }]);
    assert.deepEqual(visited, [page]);
  }
});

const user = (changes = {}) => ({ userId: 'u-1', name: 'Amina', contact: 'amina@example.com', role: 'STUDENT', roleName: 'Student', statusName: 'Active', ...changes });

test('FR-009, SRS 14.1: each user is a row leading to their details, as text only', () => {
  const rows = el('tbody', {});

  showUsers(rows, [user({ contact: '<i>x</i>' })], fakeDocument(rows));

  const [row] = rows.children;
  assert.match(row.text, /Amina.*<i>x<\/i>.*Student.*Active/);
  assert.equal(row.querySelector('a').getAttribute('href'), `${DETAILS}?id=u-1`);
});

test('with no users, the table says so', () => {
  const rows = el('tbody', {});

  showUsers(rows, [], fakeDocument(rows));

  assert.match(rows.text, /No users yet/);
});

function detailsPage(userAdmin, id = 'u-1') {
  const slot = name => el('span', { 'data-user': name });
  const role = el('select', { name: 'role' });
  const form = el('form', { 'data-form': 'user-role' }, role, el('button', { type: 'submit' }));
  const view = el('main', { 'data-view': 'user' }, slot('name'), slot('contact'), slot('status'), slot('id'), form);
  return { view, role, form, text: name => view.querySelector(`[data-user=${name}]`).text, bind: () => bindUserDetails(view, { userAdmin, id, document: fakeDocument(view) }) };
}

test('FR-009: a user\'s details show who they are, and their role is changed from there', async () => {
  const calls = [];
  const page = detailsPage({ user: async () => user(), assignRole: async (...args) => { calls.push(args); } });
  await page.bind();
  assert.deepEqual([page.text('name'), page.text('contact'), page.text('status'), page.text('id'), page.role.value], ['Amina', 'amina@example.com', 'Active', 'u-1', 'STUDENT']);

  page.role.value = 'CONTENT_CREATOR';
  await page.form.fire('submit');

  assert.deepEqual(calls, [['u-1', 'CONTENT_CREATOR']]);
});

test('an unknown user is not available', async () => {
  const page = detailsPage({ user: async () => { throw apiError(404); } });

  await page.bind();

  assert.match(page.view.text, /is not available/);
});
