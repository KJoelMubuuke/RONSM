import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createAuthentication } from '../../src/accounts/application/authentication.js';
import { InputError } from '../../src/shared/errors.js';
import { fakeApi, fakeSession, apiError } from '../fakes.js';

const student = { token: 't-1', userId: 'u-1', role: 'STUDENT', expiresAt: '2026-12-09T12:00:00Z' };

test('FR-002: signing in keeps the session the API gives', async () => {
  const { api, calls } = fakeApi({ signIn: student });
  const session = fakeSession();

  const signedIn = await createAuthentication({ api, session }).signIn(' sarah@student.ug ', 'a-long-secret');

  assert.deepEqual(calls, [['signIn', 'sarah@student.ug', 'a-long-secret']]);
  assert.deepEqual(signedIn, student);
  assert.deepEqual(session.current(), student);
});

test('FR-002: a refused sign-in keeps no session', async () => {
  const { api } = fakeApi({ signIn: apiError(401, 'Wrong contact or password.') });
  const session = fakeSession();

  await assert.rejects(createAuthentication({ api, session }).signIn('sarah@student.ug', 'wrong'), { status: 401 });
  assert.equal(session.current(), null);
});

test('FR-001, FR-004: registering signs the new student in and saves the name they gave', async () => {
  const { api, calls } = fakeApi({ register: { userId: 'u-1' }, signIn: student });
  const session = fakeSession();

  await createAuthentication({ api, session })
    .register({ displayName: ' Sarah Kiconco ', contact: ' +256772123456 ', password: 'a-long-secret' });

  assert.deepEqual(calls, [
    ['register', '+256772123456', 'a-long-secret'],
    ['signIn', '+256772123456', 'a-long-secret'],
    ['changeDisplayName', 'Sarah Kiconco'],
  ]);
  assert.deepEqual(session.current(), student);
});

test('FR-001: registering without a name only registers and signs in', async () => {
  const { api, calls } = fakeApi({ register: { userId: 'u-1' }, signIn: student });

  await createAuthentication({ api, session: fakeSession() })
    .register({ displayName: '  ', contact: 'sarah@student.ug', password: 'a-long-secret' });

  assert.deepEqual(calls.map(([method]) => method), ['register', 'signIn']);
});

test('FR-003: asks the API to send a reset code to the contact', async () => {
  const { api, calls } = fakeApi();

  await createAuthentication({ api, session: fakeSession() }).requestPasswordReset(' sarah@student.ug ');

  assert.deepEqual(calls, [['requestPasswordReset', 'sarah@student.ug']]);
});

test('FR-003: resets the password with the code', async () => {
  const { api, calls } = fakeApi();

  await createAuthentication({ api, session: fakeSession() })
    .resetPassword({ code: ' 482910 ', newPassword: 'a-new-secret', confirmation: 'a-new-secret' });

  assert.deepEqual(calls, [['confirmPasswordReset', '482910', 'a-new-secret']]);
});

test('FR-003: a new password typed differently twice is not sent', async () => {
  const { api, calls } = fakeApi();

  await assert.rejects(
    createAuthentication({ api, session: fakeSession() })
      .resetPassword({ code: '482910', newPassword: 'a-new-secret', confirmation: 'a-new-secreT' }),
    InputError);
  assert.deepEqual(calls, []);
});

test('FR-007: signing out ends the session on the API and forgets it here', async () => {
  const { api, calls } = fakeApi();
  const session = fakeSession(student);

  await createAuthentication({ api, session }).signOut();

  assert.deepEqual(calls, [['signOut']]);
  assert.equal(session.current(), null);
});

test('FR-007: signing out of a session the API already ended still forgets it', async () => {
  const { api } = fakeApi({ signOut: apiError(401) });
  const session = fakeSession(student);

  await createAuthentication({ api, session }).signOut();

  assert.equal(session.current(), null);
});

test('FR-007: signing out with no session asks nothing of the API', async () => {
  const { api, calls } = fakeApi();

  await createAuthentication({ api, session: fakeSession() }).signOut();

  assert.deepEqual(calls, []);
});

test('FR-002: the current user is whoever the API says the session belongs to', async () => {
  const { api } = fakeApi({ currentUser: { userId: 'u-1', role: 'ADMINISTRATOR' } });

  const user = await createAuthentication({ api, session: fakeSession(student) }).currentUser();

  assert.deepEqual(user, { userId: 'u-1', role: 'ADMINISTRATOR' });
});

test('FR-002: with no session there is no current user, and the API is not asked', async () => {
  const { api, calls } = fakeApi();

  assert.equal(await createAuthentication({ api, session: fakeSession() }).currentUser(), null);
  assert.deepEqual(calls, []);
});

test('FR-002: a session the API no longer accepts is forgotten', async () => {
  const { api } = fakeApi({ currentUser: apiError(401) });
  const session = fakeSession(student);

  assert.equal(await createAuthentication({ api, session }).currentUser(), null);
  assert.equal(session.current(), null);
});

test('other failures while finding the current user are reported, not hidden', async () => {
  const { api } = fakeApi({ currentUser: apiError(0, 'Cannot reach the server.') });
  const session = fakeSession(student);

  await assert.rejects(createAuthentication({ api, session }).currentUser(), { status: 0 });
  assert.deepEqual(session.current(), student);
});

test('SRS 7.3, A-40: a password is changed with the current one, and the session is then forgotten here', async () => {
  const { api, calls } = fakeApi();
  const session = fakeSession(student);

  const role = await createAuthentication({ api, session })
    .changePassword({ currentPassword: 'old-secret', newPassword: 'a-new-secret', confirmation: 'a-new-secret' });

  assert.deepEqual([calls, role, session.current()], [[['changePassword', 'old-secret', 'a-new-secret']], 'STUDENT', null]);
});

test('A-40: a new password typed differently twice is not sent, and a wrong current one keeps the session', async () => {
  const session = fakeSession(student);
  const typo = fakeApi();
  await assert.rejects(createAuthentication({ api: typo.api, session })
    .changePassword({ currentPassword: 'old-secret', newPassword: 'a-new-secret', confirmation: 'a-new-secreT' }), InputError);
  assert.deepEqual(typo.calls, []);

  const wrong = fakeApi({ changePassword: apiError(400, 'The current password is not correct') });
  await assert.rejects(createAuthentication({ api: wrong.api, session })
    .changePassword({ currentPassword: 'oops', newPassword: 'a-new-secret', confirmation: 'a-new-secret' }), { status: 400 });
  assert.equal(session.current(), student);
});
