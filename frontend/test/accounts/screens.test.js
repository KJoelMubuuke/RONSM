// The account screens: each binder takes the page's elements and the use cases, so it is tested with fakes.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindSignIn, bindRegistration, bindResetRequest, bindPasswordReset } from '../../src/accounts/ui/authentication-screens.js';
import { showAccount, bindSignOut, bindDeletionRequest, bindEditProfile } from '../../src/accounts/ui/profile-screens.js';
import { showDeletionRequests, bindRoleChange } from '../../src/accounts/ui/user-admin-screens.js';
import { guard } from '../../src/accounts/ui/guard.js';
import { SCREENS } from '../../src/shared/ui/screens.js';
import { el, fakeDocument, recordingNavigate } from '../dom.js';
import { apiError } from '../fakes.js';

const input = (name, value = '') => el('input', { name, value });
const form = (...fields) => el('form', {}, ...fields, el('button', { type: 'submit' }));

test('FR-002: signing in sends the student to the dashboard', async () => {
  const page = form(input('contact', 'sarah@student.ug'), input('password', 'a-long-secret'));
  const calls = [];
  const authentication = { signIn: async (...args) => { calls.push(args); return { role: 'STUDENT' }; } };
  const { navigate, visited } = recordingNavigate();
  bindSignIn(page, { authentication, navigate, document: fakeDocument(page) });

  await page.fire('submit');

  assert.deepEqual(calls, [['sarah@student.ug', 'a-long-secret']]);
  assert.deepEqual(visited, [SCREENS.studentDashboard]);
});

test('FR-002: a refused sign-in stays on the screen and says why', async () => {
  const page = form(input('contact'), input('password'));
  const authentication = { signIn: async () => { throw apiError(401, 'Wrong contact or password.'); } };
  const { navigate, visited } = recordingNavigate();
  bindSignIn(page, { authentication, navigate, document: fakeDocument(page) });

  await page.fire('submit');

  assert.deepEqual(visited, []);
  assert.equal(page.querySelector('[role=alert]').textContent, 'Wrong contact or password.');
});

test('FR-001: registering continues to the profile setup', async () => {
  const page = form(input('displayName', 'Sarah'), input('contact', 'sarah@student.ug'), input('password', 'a-long-secret'));
  const calls = [];
  const authentication = { register: async fields => { calls.push(fields); return { role: 'STUDENT' }; } };
  const { navigate, visited } = recordingNavigate();
  bindRegistration(page, { authentication, navigate, document: fakeDocument(page) });

  await page.fire('submit');

  assert.deepEqual(calls, [{ displayName: 'Sarah', contact: 'sarah@student.ug', password: 'a-long-secret' }]);
  assert.deepEqual(visited, [SCREENS.profileSetup]);
});

test('FR-003: asking for a reset code continues to the screen where it is typed', async () => {
  const page = form(input('contact', 'sarah@student.ug'));
  const calls = [];
  const authentication = { requestPasswordReset: async contact => calls.push(contact) };
  const { navigate, visited } = recordingNavigate();
  bindResetRequest(page, { authentication, navigate, document: fakeDocument(page) });

  await page.fire('submit');

  assert.deepEqual(calls, ['sarah@student.ug']);
  assert.deepEqual(visited, [SCREENS.resetPassword]);
});

test('FR-003: a new password is saved, then the student signs in with it', async () => {
  const page = form(input('code', '482910'), input('newPassword', 'a-new-secret'), input('confirmation', 'a-new-secret'));
  const calls = [];
  const authentication = { resetPassword: async fields => calls.push(fields) };
  const { navigate, visited } = recordingNavigate();
  bindPasswordReset(page, { authentication, navigate, document: fakeDocument(page) });

  await page.fire('submit');

  assert.deepEqual(calls, [{ code: '482910', newPassword: 'a-new-secret', confirmation: 'a-new-secret' }]);
  assert.deepEqual(visited, [SCREENS.studentLogin]);
});

test('FR-004: the account screen shows the signed-in user, as text and never as HTML', () => {
  const name = el('h2', { 'data-field': 'displayName' });
  const contact = el('span', { 'data-field': 'contact' });
  const avatar = el('div', { 'data-field': 'initials' });
  const doc = fakeDocument(name, contact, avatar);

  showAccount(doc, { displayName: 'Sarah Kiconco<script>', contact: 'sarah@student.ug', role: 'STUDENT' });

  assert.equal(name.textContent, 'Sarah Kiconco<script>');
  assert.equal(contact.textContent, 'sarah@student.ug');
  assert.equal(avatar.textContent, 'SK');
});

test('FR-009: the role is shown in words', () => {
  const role = el('span', { 'data-field': 'role' });

  showAccount(fakeDocument(role), { displayName: 'Grace', contact: 'grace@ronsm.ug', role: 'CONTENT_CREATOR' });
  assert.equal(role.textContent, 'Content creator');

  showAccount(fakeDocument(role), { displayName: 'Grace', contact: 'grace@ronsm.ug', role: 'ADMINISTRATOR' });
  assert.equal(role.textContent, 'Administrator');
});

test('FR-004: an account with no display name shows its contact instead', () => {
  const name = el('h2', { 'data-field': 'displayName' });

  showAccount(fakeDocument(name), { displayName: null, contact: '+256772123456', role: 'STUDENT' });

  assert.equal(name.textContent, '+256772123456');
});

test('FR-007: the sign-out link ends the session, then shows the sign-in screen', async () => {
  const link = el('a', { 'data-action': 'sign-out', href: '#' });
  let signedOut = false;
  const { navigate, visited } = recordingNavigate();
  bindSignOut(link, { authentication: { signOut: async () => { signedOut = true; } }, navigate, home: SCREENS.adminLogin });

  const event = await link.fire('click');

  assert.equal(event.defaultPrevented, true);
  assert.equal(signedOut, true);
  assert.deepEqual(visited, [SCREENS.adminLogin]);
});

test('FR-008: account deletion is asked for only once the user confirms', async () => {
  const button = el('button', { 'data-action': 'request-deletion' });
  let asked = 0;
  const profile = { requestAccountDeletion: async () => { asked += 1; } };
  const { navigate, visited } = recordingNavigate();
  let answer = false;
  bindDeletionRequest(button, { profile, navigate, confirm: () => answer, alert: () => {} });

  await button.fire('click');
  assert.equal(asked, 0);

  answer = true;
  await button.fire('click');
  assert.equal(asked, 1);
  assert.deepEqual(visited, [SCREENS.studentLogin]);
});

test('FR-008: a refused deletion is reported', async () => {
  const button = el('button', { 'data-action': 'request-deletion' });
  const alerts = [];
  const profile = { requestAccountDeletion: async () => { throw apiError(500, 'Something went wrong.'); } };
  bindDeletionRequest(button, { profile, navigate: () => assert.fail('must stay'), confirm: () => true, alert: m => alerts.push(m) });

  await button.fire('click');

  assert.deepEqual(alerts, ['Something went wrong.']);
});

test('FR-004: editing the profile starts from the current name and saves the new one', async () => {
  const name = input('displayName');
  const page = form(name);
  const saved = [];
  const profile = { changeDisplayName: async value => saved.push(value) };
  const { navigate, visited } = recordingNavigate();

  bindEditProfile(page, { profile, current: { displayName: 'Sarah Kiconco' }, navigate, document: fakeDocument(page) });
  assert.equal(name.value, 'Sarah Kiconco');

  name.value = 'Sarah K.';
  await page.fire('submit');
  assert.deepEqual(saved, ['Sarah K.']);
  assert.deepEqual(visited, [SCREENS.myAccount]);
});

test('FR-008: administrators see each account waiting for deletion, as text', () => {
  const rows = el('tbody', {});
  const doc = fakeDocument(rows);

  showDeletionRequests(rows, [
    { userId: 'u-1', contact: '<i>old@student.ug</i>', displayName: 'Old Student', role: 'STUDENT', status: 'DELETION_REQUESTED' },
    { userId: 'u-2', contact: '+256700000000', displayName: null, role: 'STUDENT', status: 'DELETION_REQUESTED' },
  ], doc);

  assert.equal(rows.children.length, 2);
  assert.deepEqual(rows.children[0].children.map(cell => cell.text), ['Old Student', '<i>old@student.ug</i>', 'STUDENT', 'u-1']);
  assert.equal(rows.children[1].children[0].text, '—');
});

test('FR-008: with no account waiting, the table says so', () => {
  const rows = el('tbody', {});

  showDeletionRequests(rows, [], fakeDocument(rows));

  assert.equal(rows.children.length, 1);
  assert.match(rows.text, /No account is waiting/);
});

test('FR-009: an administrator gives a user a role and sees it confirmed', async () => {
  const page = form(input('userId', 'u-1'), el('select', { name: 'role', value: 'CONTENT_CREATOR' }));
  const calls = [];
  bindRoleChange(page, { userAdmin: { assignRole: async (...args) => calls.push(args) }, document: fakeDocument(page) });

  await page.fire('submit');

  assert.deepEqual(calls, [['u-1', 'CONTENT_CREATOR']]);
  assert.match(page.querySelector('[role=alert]').textContent, /CONTENT_CREATOR/);
});

test('FR-009: a role change the API refuses is shown', async () => {
  const page = form(input('userId', 'u-1'), el('select', { name: 'role', value: 'ADMINISTRATOR' }));
  bindRoleChange(page, { userAdmin: { assignRole: async () => { throw apiError(403, 'Only administrators can do that.'); } }, document: fakeDocument(page) });

  await page.fire('submit');

  assert.equal(page.querySelector('[role=alert]').textContent, 'Only administrators can do that.');
});

test('FR-002: a screen for signed-in users sends visitors to sign in', async () => {
  const { navigate, visited } = recordingNavigate();

  const user = await guard('signed-in', { authentication: { currentUser: async () => null }, navigate });

  assert.equal(user, null);
  assert.deepEqual(visited, [SCREENS.studentLogin]);
});

test('FR-009: a staff screen sends visitors to the staff sign-in, and students to their dashboard', async () => {
  const visitor = recordingNavigate();
  await guard('staff', { authentication: { currentUser: async () => null }, navigate: visitor.navigate });
  assert.deepEqual(visitor.visited, [SCREENS.adminLogin]);

  const student = recordingNavigate();
  const user = await guard('staff', { authentication: { currentUser: async () => ({ role: 'STUDENT' }) }, navigate: student.navigate });
  assert.equal(user, null);
  assert.deepEqual(student.visited, [SCREENS.studentDashboard]);
});

test('FR-009: the right user stays on the screen', async () => {
  const { navigate, visited } = recordingNavigate();
  const administrator = { userId: 'u-1', role: 'ADMINISTRATOR' };

  assert.deepEqual(await guard('staff', { authentication: { currentUser: async () => administrator }, navigate }), administrator);
  assert.deepEqual(await guard('signed-in', { authentication: { currentUser: async () => administrator }, navigate }), administrator);
  assert.deepEqual(visited, []);
});
