import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createUserAdmin } from '../../src/accounts/application/user-admin.js';
import { fakeAccountsApi } from '../fakes.js';

test('FR-008: lists the accounts waiting to be deleted', async () => {
  const waiting = [{ userId: 'u-9', contact: 'old@student.ug', status: 'DELETION_REQUESTED' }];
  const { api } = fakeAccountsApi({ deletionRequests: waiting });

  assert.deepEqual(await createUserAdmin({ api }).deletionRequests(), waiting);
});

test('FR-009: gives a user a role', async () => {
  const { api, calls } = fakeAccountsApi();

  await createUserAdmin({ api }).assignRole(' 6f1c2a10-0000-4000-8000-000000000001 ', 'CONTENT_CREATOR');

  assert.deepEqual(calls, [['assignRole', '6f1c2a10-0000-4000-8000-000000000001', 'CONTENT_CREATOR']]);
});

test('FR-009: the roles to choose from are the ones the API knows', async () => {
  const { ROLES } = await import('../../src/accounts/application/user-admin.js');

  assert.deepEqual(ROLES, ['STUDENT', 'CONTENT_CREATOR', 'ADMINISTRATOR']);
});
