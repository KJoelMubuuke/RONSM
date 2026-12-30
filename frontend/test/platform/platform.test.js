import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createPlatformApi } from '../../src/platform/infrastructure/platform-api.js';
import { createAuditLog } from '../../src/platform/application/audit-log.js';
import { createReports, createOverview } from '../../src/platform/application/reports.js';
import { fakeApi, recordingHttp } from '../fakes.js';

const UGX = amount => ({ amount, currency: 'UGX' });

test('the adapter calls the platform endpoints of rest-api/README.md', async () => {
  const { http, calls } = recordingHttp();
  const api = createPlatformApi(http);
  await api.auditLog();
  await api.salesReport('2026-11-15', '2026-12-14');
  await api.users();
  await api.reviewQueue();
  assert.deepEqual(calls, [
    ['get', '/api/admin/audit-log'],
    ['get', '/api/admin/sales-report?from=2026-11-15&to=2026-12-14'],
    ['get', '/api/admin/users'],
    ['get', '/api/content/review-queue'],
  ]);
});

test('SRS 14.1: the audit log names the staff user and says the action in words', async () => {
  const { api } = fakeApi({
    auditLog: [{ actor: 'u-1', action: 'RESOLVE_SUPPORT', target: 'r-9', occurredAt: '2026-12-14T09:30:00Z' },
               { actor: 'u-gone', action: 'ANNOUNCE', target: 'Exams', occurredAt: '2026-12-13T08:00:00Z' }],
    users: [{ id: 'u-1', contact: 'admin@example.org' }],
  });
  assert.deepEqual(await createAuditLog({ api }).entries(), [
    { who: 'admin@example.org', action: 'Resolve support', target: 'r-9', when: '14 Dec 2026, 09:30' },
    { who: 'u-gone', action: 'Announce', target: 'Exams', when: '13 Dec 2026, 08:00' },
  ]);
});

test('SRS 4.3: a sales report covers the last 30 days unless told otherwise, with money in words', async () => {
  const { api, calls } = fakeApi({
    salesReport: { from: '2026-11-15', to: '2026-12-14', totals: [UGX(15000)],
      lines: [{ resource: '/api/content/premium-guides/g-1', title: 'Maths P1 guide', purchases: 3, revenue: UGX(15000) }] },
  });
  const report = await createReports({ api, today: () => '2026-12-14' }).sales();
  assert.deepEqual(calls[0], ['salesReport', '2026-11-15', '2026-12-14']);
  assert.equal(report.purchases, 3);
  assert.deepEqual(report.totals, ['UGX 15,000']);
  assert.deepEqual(report.lines, [{ title: 'Maths P1 guide', purchases: 3, revenue: 'UGX 15,000' }]);
});

test('SRS 14.1: the overview counts students, what waits for review, and the last 30 days of sales', async () => {
  const { api } = fakeApi({
    users: [{ id: 'a', role: 'STUDENT' }, { id: 'b', role: 'STUDENT' }, { id: 'c', role: 'ADMINISTRATOR' }],
    reviewQueue: [{ id: 'l-1', title: 'Projectile motion' }],
    salesReport: { from: '2026-11-15', to: '2026-12-14', totals: [], lines: [] },
  });
  const overview = await createOverview({ api, today: () => '2026-12-14' }).summary();
  assert.equal(overview.students, 2);
  assert.deepEqual(overview.awaiting, ['Projectile motion']);
  assert.equal(overview.purchases, 0);
  assert.deepEqual(overview.revenue, ['None yet']);
});

test('A-42: the settings adapter reads and changes the platform settings', async () => {
  const { http, calls } = recordingHttp();
  const api = createPlatformApi(http);
  await api.settings();
  await api.changeSettings({ premiumGuideReviewRequired: false });
  assert.deepEqual(calls, [['get', '/api/admin/settings'], ['put', '/api/admin/settings', { premiumGuideReviewRequired: false }]]);
});

test('A-52: the lesson pass adapter reads the passes and changes one\'s price', async () => {
  const { http, calls } = recordingHttp();
  const api = createPlatformApi(http);
  await api.lessonPasses();
  await api.changeLessonPassPrice('WEEKLY', { amount: 7000, currency: 'UGX' });
  assert.deepEqual(calls, [['get', '/api/lesson-passes'], ['put', '/api/admin/lesson-passes/WEEKLY/price', { amount: 7000, currency: 'UGX' }]]);
});
