import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createAccountsApi } from '../../src/accounts/infrastructure/accounts-api.js';
import { recordingHttp } from '../fakes.js';

// Each port method and the request it makes: the endpoints in rest-api/README.md.
const requests = [
  ['register', ['a@b.ug', 'pw'], ['post', '/api/auth/register', { contact: 'a@b.ug', password: 'pw' }]],
  ['signIn', ['a@b.ug', 'pw'], ['post', '/api/auth/sign-in', { contact: 'a@b.ug', password: 'pw' }]],
  ['currentUser', [], ['get', '/api/auth/session']],
  ['signOut', [], ['post', '/api/auth/sign-out']],
  ['requestPasswordReset', ['a@b.ug'], ['post', '/api/auth/password-reset', { contact: 'a@b.ug' }]],
  ['confirmPasswordReset', ['482910', 'pw'], ['post', '/api/auth/password-reset/confirm', { code: '482910', newPassword: 'pw' }]],
  ['profile', [], ['get', '/api/me']],
  ['changeDisplayName', ['Sarah'], ['put', '/api/me/display-name', { displayName: 'Sarah' }]],
  ['requestAccountDeletion', [], ['delete', '/api/me']],
  ['deletionRequests', [], ['get', '/api/admin/deletion-requests']],
  ['assignRole', ['u/1', 'ADMINISTRATOR'], ['put', '/api/admin/users/u%2F1/role', { role: 'ADMINISTRATOR' }]],
  ['changePassword', ['old-secret', 'new-secret'], ['put', '/api/auth/password', { currentPassword: 'old-secret', newPassword: 'new-secret' }]],
  ['users', [], ['get', '/api/admin/users']],
  ['user', ['u/1'], ['get', '/api/admin/users/u%2F1']],
  ['levels', [], ['get', '/api/curriculum/levels']],
  ['subjects', [], ['get', '/api/curriculum/subjects']],
  ['selectEducationLevel', ['l-4'], ['put', '/api/me/education-level', { educationLevelId: 'l-4' }]],
  ['selectPreferredSubjects', [['s-1', 's-2']], ['put', '/api/me/preferred-subjects', { subjectIds: ['s-1', 's-2'] }]],
];

for (const [method, args, request] of requests) {
  test(`${method} calls ${request[0].toUpperCase()} ${request[1]}`, async () => {
    const { http, calls } = recordingHttp();

    const answer = await createAccountsApi(http)[method](...args);

    assert.deepEqual(calls, [request]);
    assert.equal(answer, 'answer');
  });
}

test('the adapter offers exactly the methods the use cases need', () => {
  const { http } = recordingHttp();

  assert.deepEqual(Object.keys(createAccountsApi(http)).sort(), requests.map(([method]) => method).sort());
});
