import { test } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { SCREENS, homeFor, signInFor, isStaff } from '../../src/shared/ui/screens.js';
import { onSubmit, showMessage } from '../../src/shared/ui/forms.js';
import { el, fakeDocument } from '../dom.js';

test('every named screen exists', () => {
  for (const [name, path] of Object.entries(SCREENS)) {
    assert.ok(existsSync(fileURLToPath(new URL(`../../src${path}`, import.meta.url))), `${name}: ${path}`);
  }
});

test('FR-009: students start on their dashboard, staff on the administration overview', () => {
  assert.equal(homeFor('STUDENT'), SCREENS.studentDashboard);
  assert.equal(homeFor('CONTENT_CREATOR'), SCREENS.adminOverview);
  assert.equal(homeFor('ADMINISTRATOR'), SCREENS.adminOverview);
});

test('staff sign in on the staff screen, students on the student screen', () => {
  assert.equal(signInFor('staff'), SCREENS.adminLogin);
  assert.equal(signInFor('signed-in'), SCREENS.studentLogin);
  assert.equal(isStaff('STUDENT'), false);
  assert.equal(isStaff('CONTENT_CREATOR'), true);
});

test('a form hands its named fields to the action instead of reloading the page', async () => {
  const form = el('form', {}, el('input', { name: 'contact', value: 'sarah@student.ug' }), el('input', { name: 'password', value: 'pw' }), el('button', { type: 'submit' }));
  const received = [];
  onSubmit(form, async fields => received.push(fields), fakeDocument(form));

  const event = await form.fire('submit');

  assert.equal(event.defaultPrevented, true);
  assert.deepEqual(received, [{ contact: 'sarah@student.ug', password: 'pw' }]);
  assert.equal(form.querySelector('[type=submit]').disabled, false, 'the button works again afterwards');
});

test('a refusal is shown in the form as an alert, and cleared on the next try', async () => {
  const form = el('form', {}, el('button', { type: 'submit' }));
  const doc = fakeDocument(form);
  let fail = true;
  onSubmit(form, async () => { if (fail) throw new Error('Wrong contact or password.'); }, doc);

  await form.fire('submit');
  const message = form.querySelector('[role=alert]');
  assert.equal(message.textContent, 'Wrong contact or password.');
  assert.equal(message.hidden, false);

  fail = false;
  await form.fire('submit');
  assert.equal(message.hidden, true);
});

test('a confirmation can be shown in a form too', () => {
  const form = el('form', {});
  showMessage(form, 'Role saved.', fakeDocument(form), 'success');

  const message = form.querySelector('[role=alert]');
  assert.equal(message.textContent, 'Role saved.');
  assert.match(message.className, /primary-green/);
});
