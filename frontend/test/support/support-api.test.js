import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createSupportApi } from '../../src/support/infrastructure/support-api.js';
import { recordingHttp } from '../fakes.js';

const requests = [
  ['submit', [{ category: 'GENERAL', message: 'Help' }], ['post', '/api/support/requests', { category: 'GENERAL', message: 'Help' }]],
  ['mine', [], ['get', '/api/support/requests/mine']],
  ['open', [], ['get', '/api/support/requests']],
  ['resolve', ['r/1', 'Done'], ['post', '/api/support/requests/r%2F1/resolve', { note: 'Done' }]],
  ['user', ['u/1'], ['get', '/api/admin/users/u%2F1']],
];

for (const [method, args, request] of requests) {
  test(`${method} calls ${request[0].toUpperCase()} ${request[1]} (FR-052, FR-071, FR-072)`, async () => {
    const { http, calls } = recordingHttp();

    assert.equal(await createSupportApi(http)[method](...args), 'answer');
    assert.deepEqual(calls, [request]);
  });
}
