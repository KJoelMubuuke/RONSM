import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createUserAdmin } from '../../src/accounts/application/user-admin.js';
import { fakeApi } from '../fakes.js';

test('FR-008: lists the accounts waiting to be deleted', async () => {
  const waiting = [{ userId: 'u-9', contact: 'old@student.ug', status: 'DELETION_REQUESTED' }];
  const { api } = fakeApi({ deletionRequests: waiting });

  assert.deepEqual(await createUserAdmin({ api }).deletionRequests(), waiting);
});

test('FR-009: gives a user a role', async () => {
  const { api, calls } = fakeApi();

  await createUserAdmin({ api }).assignRole(' 6f1c2a10-0000-4000-8000-000000000001 ', 'CONTENT_CREATOR');

  assert.deepEqual(calls, [['assignRole', '6f1c2a10-0000-4000-8000-000000000001', 'CONTENT_CREATOR']]);
});

test('FR-009: the roles to choose from are the ones the API knows', async () => {
  const { ROLES } = await import('../../src/accounts/application/user-admin.js');

  assert.deepEqual(ROLES, ['STUDENT', 'CONTENT_CREATOR', 'ADMINISTRATOR']);
});

const profile = (changes = {}) => ({
  userId: 'u-1', contact: 'amina@example.com', displayName: 'Amina', role: 'STUDENT', status: 'ACTIVE', ...changes,
});

test('FR-009, SRS 14.1: every user is listed with their name, contact, role and status in words', async () => {
  const { api } = fakeApi({ users: [profile(), profile({ userId: 'u-2', contact: 'admin@example.com', displayName: null, role: 'ADMINISTRATOR', status: 'DELETION_REQUESTED' })] });

  const users = await createUserAdmin({ api }).users();

  assert.deepEqual(users.map(user => [user.userId, user.name, user.contact, user.roleName, user.statusName]), [
    ['u-1', 'Amina', 'amina@example.com', 'Student', 'Active'],
    ['u-2', '—', 'admin@example.com', 'Administrator', 'Deletion requested'],
  ]);
});

test('FR-009: one user is read by id', async () => {
  const { api, calls } = fakeApi({ user: profile() });

  const user = await createUserAdmin({ api }).user('u-1');

  assert.deepEqual([user.name, user.role, calls], ['Amina', 'STUDENT', [['user', 'u-1']]]);
});
