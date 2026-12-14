import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createNotificationsApi } from '../../src/notifications/infrastructure/notifications-api.js';
import { createNotifications } from '../../src/notifications/application/notifications.js';
import { fakeApi, recordingHttp } from '../fakes.js';

test('SRS 6.9: the adapter reads the inbox and preferences, marks read and sets the opt-in', async () => {
  const { http, calls } = recordingHttp();
  const api = createNotificationsApi(http);

  await api.inbox();
  await api.markRead('n/1');
  await api.preferences();
  await api.setNewContentAlerts(true);

  assert.deepEqual(calls, [
    ['get', '/api/notifications'], ['post', '/api/notifications/n%2F1/read'],
    ['get', '/api/notifications/preferences'], ['put', '/api/notifications/preferences', { newContentAlerts: true }],
  ]);
});

test('SRS 6.9: each notification says its kind in words, its day, and whether it is read', async () => {
  const { api } = fakeApi({ inbox: [{ id: 'n-1', category: 'PURCHASE_CONFIRMATION', title: 'Guide unlocked', body: 'Worked answers is yours.', about: null, createdAt: '2026-12-14T08:00:00Z', read: false }] });

  const [notice] = await createNotifications({ api }).inbox();

  assert.deepEqual([notice.categoryName, notice.day, notice.read, notice.title], ['Purchase', '14 Dec 2026', false, 'Guide unlocked']);
});

test('SRS 6.9: marking read and the opt-in go to the API', async () => {
  const { api, calls } = fakeApi({ preferences: { newContentAlerts: false } });
  const notifications = createNotifications({ api });

  await notifications.markRead('n-1');
  assert.equal(await notifications.newContentAlerts(), false);
  await notifications.setNewContentAlerts(true);

  assert.deepEqual(calls, [['markRead', 'n-1'], ['preferences'], ['setNewContentAlerts', true]]);
});
