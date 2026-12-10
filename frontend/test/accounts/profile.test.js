import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createProfile } from '../../src/accounts/application/profile.js';
import { fakeApi, fakeSession } from '../fakes.js';

const student = { token: 't-1', userId: 'u-1', role: 'STUDENT', expiresAt: '2026-12-09T12:00:00Z' };
const profile = {
  userId: 'u-1', contact: 'sarah@student.ug', role: 'STUDENT', status: 'ACTIVE',
  displayName: 'Sarah Kiconco', educationLevelId: null, preferredSubjectIds: [],
};

test('FR-004: loads the profile of the signed-in user', async () => {
  const { api } = fakeApi({ profile });

  assert.deepEqual(await createProfile({ api, session: fakeSession(student) }).load(), profile);
});

test('FR-004: changes the display name', async () => {
  const { api, calls } = fakeApi();

  await createProfile({ api, session: fakeSession(student) }).changeDisplayName(' Sarah K. ');

  assert.deepEqual(calls, [['changeDisplayName', 'Sarah K.']]);
});

test('FR-008: asking to delete the account forgets the session, which the API has ended', async () => {
  const { api, calls } = fakeApi();
  const session = fakeSession(student);

  await createProfile({ api, session }).requestAccountDeletion();

  assert.deepEqual(calls, [['requestAccountDeletion']]);
  assert.equal(session.current(), null);
});

test('FR-008: a deletion the API refused keeps the session', async () => {
  const { api } = fakeApi({ requestAccountDeletion: new Error('refused') });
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

const levels = [{ id: 'l-4', code: 'S4', name: 'Senior 4', stage: 'LOWER_SECONDARY' }];
const subjects = [{ id: 's-1', name: 'Biology' }, { id: 's-2', name: 'Physics' }];

test('FR-005, FR-006: the choices are the levels and subjects of the curriculum', async () => {
  const { api } = fakeApi({ levels, subjects });

  assert.deepEqual(await createProfile({ api, session: fakeSession(student) }).choices(), { levels, subjects });
});

test('FR-005: choosing a class saves it', async () => {
  const { api, calls } = fakeApi();

  await createProfile({ api, session: fakeSession(student) }).chooseLevel('l-4');

  assert.deepEqual(calls, [['selectEducationLevel', 'l-4']]);
});

test('FR-006: choosing subjects saves them, and choosing none clears them', async () => {
  const { api, calls } = fakeApi();
  const use = createProfile({ api, session: fakeSession(student) });

  await use.chooseSubjects(['s-1', 's-2']);
  await use.chooseSubjects([]);

  assert.deepEqual(calls, [['selectPreferredSubjects', ['s-1', 's-2']], ['selectPreferredSubjects', []]]);
});
