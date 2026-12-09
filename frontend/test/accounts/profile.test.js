import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createProfile } from '../../src/accounts/application/profile.js';
import { fakeAccountsApi, fakeSession } from '../fakes.js';

const student = { token: 't-1', userId: 'u-1', role: 'STUDENT', expiresAt: '2026-12-09T12:00:00Z' };
const profile = {
  userId: 'u-1', contact: 'sarah@student.ug', role: 'STUDENT', status: 'ACTIVE',
  displayName: 'Sarah Kiconco', educationLevelId: null, preferredSubjectIds: [],
};

test('FR-004: loads the profile of the signed-in user', async () => {
  const { api } = fakeAccountsApi({ profile });

  assert.deepEqual(await createProfile({ api, session: fakeSession(student) }).load(), profile);
});

test('FR-004: changes the display name', async () => {
  const { api, calls } = fakeAccountsApi();

  await createProfile({ api, session: fakeSession(student) }).changeDisplayName(' Sarah K. ');

  assert.deepEqual(calls, [['changeDisplayName', 'Sarah K.']]);
});

test('FR-008: asking to delete the account forgets the session, which the API has ended', async () => {
  const { api, calls } = fakeAccountsApi();
  const session = fakeSession(student);

  await createProfile({ api, session }).requestAccountDeletion();

  assert.deepEqual(calls, [['requestAccountDeletion']]);
  assert.equal(session.current(), null);
});

test('FR-008: a deletion the API refused keeps the session', async () => {
  const { api } = fakeAccountsApi({ requestAccountDeletion: new Error('refused') });
  const session = fakeSession(student);

  await assert.rejects(createProfile({ api, session }).requestAccountDeletion());
  assert.deepEqual(session.current(), student);
});

test('initials for the avatar come from the display name, or the contact when there is none', async () => {
  const { initials } = await import('../../src/accounts/application/profile.js');

  assert.equal(initials({ displayName: 'Sarah Kiconco', contact: 'sarah@student.ug' }), 'SK');
  assert.equal(initials({ displayName: 'grace', contact: 'grace@ronsm.ug' }), 'G');
  assert.equal(initials({ displayName: null, contact: 'sarah@student.ug' }), 'S');
  assert.equal(initials({ displayName: null, contact: '+256772123456' }), '+');
});
