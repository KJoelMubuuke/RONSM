import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindAuditLog, bindReports, bindOverview, bindSettings } from '../../src/platform/ui/platform-screens.js';
import { el, fakeDocument } from '../dom.js';

test('SRS 14.1: the audit log lists each action as a row', async () => {
  const rows = el('tbody', { 'data-list': 'audit' });
  const view = el('main', { 'data-view': 'audit-log' }, el('table', {}, rows));
  await bindAuditLog(view, { auditLog: { entries: async () => [{ who: 'admin@example.org', action: 'Announce', target: 'Exams', when: '13 Dec 2026, 08:00' }] }, document: fakeDocument(view) });
  assert.match(rows.text, /admin@example\.org.*Announce.*Exams.*13 Dec 2026, 08:00/);
});

test('an empty audit log says so', async () => {
  const rows = el('tbody', { 'data-list': 'audit' });
  const view = el('main', { 'data-view': 'audit-log' }, rows);
  await bindAuditLog(view, { auditLog: { entries: async () => [] }, document: fakeDocument(view) });
  assert.match(rows.text, /Nothing has been recorded yet/);
});

test('SRS 4.3: reports show the period, totals and best sellers, and a new period is asked for', async () => {
  const asked = [];
  const reports = { sales: async (period = {}) => { asked.push(period); return { from: period.from ?? '2026-11-15', to: period.to ?? '2026-12-14', purchases: 3, totals: ['UGX 15,000'], lines: [{ title: 'Maths P1 guide', purchases: 3, revenue: 'UGX 15,000' }] }; } };
  const from = el('input', { name: 'from' });
  const to = el('input', { name: 'to' });
  const form = el('form', { 'data-form': 'period' }, from, to, el('button', { type: 'submit' }));
  const view = el('main', { 'data-view': 'reports' }, form, el('p', { 'data-report': 'purchases' }), el('p', { 'data-report': 'revenue' }), el('tbody', { 'data-list': 'sales' }));
  await bindReports(view, { reports, document: fakeDocument(view) });
  assert.equal(from.value, '2026-11-15');
  assert.equal(view.querySelector('[data-report=purchases]').text, '3');
  assert.equal(view.querySelector('[data-report=revenue]').text, 'UGX 15,000');
  assert.match(view.querySelector('[data-list=sales]').text, /Maths P1 guide.*3.*UGX 15,000/);

  from.value = '2026-01-01';
  to.value = '2026-01-31';
  await form.fire('submit');
  assert.deepEqual(asked.at(-1), { from: '2026-01-01', to: '2026-01-31' });
});

test('SRS 14.1: the overview fills its counts and what waits for review', async () => {
  const view = el('main', { 'data-view': 'overview' },
    ...['students', 'awaiting-count', 'purchases', 'revenue'].map(name => el('p', { 'data-overview': name })), el('div', { 'data-list': 'awaiting' }));
  await bindOverview(view, { overview: { summary: async () => ({ students: 2, awaiting: ['Projectile motion'], purchases: 0, revenue: ['None yet'] }) }, document: fakeDocument(view) });
  assert.equal(view.querySelector('[data-overview=students]').text, '2');
  assert.equal(view.querySelector('[data-overview=awaiting-count]').text, '1');
  assert.equal(view.querySelector('[data-overview=revenue]').text, 'None yet');
  assert.match(view.querySelector('[data-list=awaiting]').text, /Projectile motion/);
});

test('A-42: administrators turn review of premium guides on or off; free papers stay fixed', async () => {
  const changed = [];
  const review = el('input', { type: 'checkbox', name: 'premiumGuideReviewRequired' });
  const papers = el('input', { type: 'checkbox', name: 'questionPapersFree' });
  const view = el('main', { 'data-view': 'settings' }, review, papers, el('p', { 'data-settings': 'status' }));
  const settings = { load: async () => ({ premiumGuideReviewRequired: true, questionPapersFree: true }), change: async values => { changed.push(values); } };
  await bindSettings(view, { settings, document: fakeDocument(view) });
  assert.equal(review.checked, true);
  assert.equal(papers.checked, true);
  assert.equal(papers.disabled, true);

  review.checked = false;
  await review.fire('change');
  assert.deepEqual(changed, [{ premiumGuideReviewRequired: false }]);
  assert.match(view.querySelector('[data-settings=status]').text, /Saved/);
});

test('A-52: administrators set the lesson pass prices; only the prices changed are saved', async () => {
  const changed = [];
  const inputs = ['DAILY', 'WEEKLY', 'MONTHLY'].map(plan => el('input', { type: 'number', name: plan }));
  const status = el('p', { 'data-passes': 'status' });
  const form = el('form', { 'data-form': 'lesson-pass-prices' }, ...inputs, el('button', { type: 'submit' }), status);
  const view = el('main', { 'data-view': 'settings' }, el('input', { type: 'checkbox', name: 'premiumGuideReviewRequired' }),
    el('p', { 'data-settings': 'status' }), form);
  const offer = (plan, amount) => ({ plan, price: { amount, currency: 'UGX' } });
  const passes = {
    load: async () => ({ offers: [offer('DAILY', 1500), offer('WEEKLY', 8000), offer('MONTHLY', 25000)], activeUntil: null }),
    change: async (plan, price) => { changed.push([plan, price]); },
  };
  const settings = { load: async () => ({ premiumGuideReviewRequired: true }), change: async () => {} };

  await bindSettings(view, { settings, passes, document: fakeDocument(view) });
  assert.deepEqual(inputs.map(input => input.value), ['1500', '8000', '25000']);

  inputs[1].value = '7000';
  await form.fire('submit');

  assert.deepEqual(changed, [['WEEKLY', { amount: 7000, currency: 'UGX' }]]);
  assert.equal(status.text, 'Saved. New purchases pay the new prices.');
});
