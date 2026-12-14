// The administrator's payment screens (SRS 14.1): transactions, one transaction, purchases and prices.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  bindPricingManagement, bindPurchasesManagement, bindTransactionDetails, bindTransactionManagement,
} from '../../src/commerce/ui/transaction-screens.js';
import { el, fakeDocument } from '../dom.js';
import { apiError, fakeApi } from '../fakes.js';
import { receipt } from './fixtures.js';

const DETAILS = '/commerce/pages/admin-transaction-details/TransactionDetails.html';
const transaction = (changes = {}) => ({ ...receipt(changes), student: 'Amina (amina@school.ug)', ...changes });

/** As on the page: the status filter and the table. */
function managementScreen(transactions) {
  const filter = el('select', { 'data-filter': 'status' });
  const list = el('tbody', { 'data-list': 'transactions' });
  const view = el('section', { 'data-view': 'transactions' }, filter, el('table', {}, list));
  const document = fakeDocument(view);
  const ready = bindTransactionManagement(view, { transactions: fakeApi({ all: transactions }).api, document });
  const rows = () => list.querySelectorAll('tr').map(row => row.querySelectorAll('td').map(cell => cell.text));
  return { ready, filter, list, rows };
}

test('FR-068, SRS 14.1: each transaction shows its reference, student, amount and status, and leads to its details', async () => {
  const { ready, list, rows } = managementScreen([
    transaction({ id: 'p-2', reference: 'TEST-2' }),
    transaction({ status: 'CANCELLED', statusLabel: 'Cancelled', reference: '' }),
  ]);
  await ready;

  assert.deepEqual(rows(), [
    ['TEST-2', 'Amina (amina@school.ug)', 'UGX 15,000', 'Pending', 'View'],
    ['—', 'Amina (amina@school.ug)', 'UGX 15,000', 'Cancelled', 'View'],
  ]);
  assert.equal(list.querySelector('a').getAttribute('href'), `${DETAILS}?id=p-2`);
});

test('SRS 12.3: the filter offers every status with how many transactions have it, and shows only those', async () => {
  const { ready, filter, rows } = managementScreen([
    transaction({ id: 'p-2', reference: 'TEST-2' }),
    transaction({ status: 'COMPLETED', statusLabel: 'Completed' }),
    transaction({ id: 'p-3', reference: 'TEST-3' }),
  ]);
  await ready;

  assert.deepEqual(filter.querySelectorAll('option').map(option => [option.value, option.text]), [
    ['', 'All Statuses (3)'], ['INITIATED', 'Initiated (0)'], ['PENDING', 'Pending (2)'], ['COMPLETED', 'Completed (1)'],
    ['FAILED', 'Failed (0)'], ['CANCELLED', 'Cancelled (0)'], ['REFUNDED', 'Refunded (0)'],
  ]);
  filter.value = 'PENDING';
  await filter.fire('change');
  assert.deepEqual(rows().map(([reference]) => reference), ['TEST-2', 'TEST-3']);
  filter.value = 'FAILED';
  await filter.fire('change');
  assert.deepEqual(rows(), [['No transaction has this status.']]);
});

test('before any payment, the list says so', async () => {
  const { ready, rows } = managementScreen([]);
  await ready;

  assert.deepEqual(rows(), [['No payment has been made yet.']]);
});

/** As on the page: the breadcrumb, the heading and status, the facts, Record refund and Check with the provider. */
function detailsScreen(answers, { confirm = () => true, id = 'p-1' } = {}) {
  const slot = name => el('span', { 'data-transaction': name });
  const view = el('section', { 'data-view': 'transaction' }, el('h1', { 'data-transaction': 'heading' }), slot('status'),
    slot('student'), slot('item'), slot('amount'), slot('method'), slot('started'), slot('completed'), slot('reconciliation'),
    el('div', { 'data-part': 'refund', hidden: '' }, el('button', { type: 'button', 'data-action': 'refund' })),
    el('div', { 'data-part': 'check', hidden: '' }, el('button', { type: 'button', 'data-action': 'check' })));
  const document = fakeDocument(el('nav', {}, slot('crumb')), view);
  const { api: transactions, calls } = fakeApi(answers);
  const asked = [];
  const ready = bindTransactionDetails(view, { transactions, id, document, confirm: text => { asked.push(text); return confirm(text); } });
  const shown = name => document.querySelector(`[data-transaction=${name}]`);
  return { view, ready, calls, asked, shown, part: name => view.querySelector(`[data-part=${name}]`) };
}

const completed = transaction({
  status: 'COMPLETED', statusLabel: 'Completed', completed: '14 Dec 2026',
  reconciliation: 'Verified by the server with the provider; access was granted.',
});

test('FR-050, SRS 14.1: a transaction shows its reference, status, student, item, amount, way of paying, days and reconciliation', async () => {
  const { ready, shown, part, calls } = detailsScreen({ one: completed });
  await ready;

  assert.deepEqual(calls, [['one', 'p-1']]);
  assert.equal(shown('crumb').text, 'TEST-1');
  assert.equal(shown('heading').text, 'Transaction TEST-1');
  assert.equal(shown('status').text, 'Completed');
  assert.equal(shown('student').text, 'Amina (amina@school.ug)');
  assert.equal(shown('item').text, 'Guide: Worked answers');
  assert.equal(shown('amount').text, 'UGX 15,000');
  assert.equal(shown('method').text, 'Mobile Money');
  assert.equal(shown('started').text, '14 Dec 2026');
  assert.equal(shown('completed').text, '14 Dec 2026');
  assert.equal(shown('reconciliation').text, 'Verified by the server with the provider; access was granted.');
  assert.equal(part('refund').hidden, false, 'only a completed payment is refunded');
  assert.ok(part('check').hidden);
});

test('FR-072, A-26: a refund is recorded only after the administrator confirms; the student then loses access', async () => {
  const refunded = transaction({ status: 'REFUNDED', statusLabel: 'Refunded', reconciliation: 'Refunded: the access it paid for was removed.' });
  const declined = detailsScreen({ one: completed }, { confirm: () => false });
  const accepted = detailsScreen({ one: completed, refund: refunded });
  await Promise.all([declined.ready, accepted.ready]);

  await declined.view.querySelector('[data-action=refund]').fire('click');
  await accepted.view.querySelector('[data-action=refund]').fire('click');

  assert.deepEqual(declined.asked, ['Record a refund for “Worked answers” (TEST-1)? Do this only after the money has been '
    + 'returned through the provider. The student will no longer have access to it.']);
  assert.deepEqual(declined.calls.map(([name]) => name), ['one']);
  assert.deepEqual(accepted.calls.at(-1), ['refund', completed]);
  assert.equal(accepted.shown('status').text, 'Refunded');
  assert.ok(accepted.part('refund').hidden);
  assert.equal(accepted.view.querySelector('[role=alert]').text, 'The refund is recorded. The student no longer has access to “Worked answers”.');
});

test('FR-072: a pending payment is checked again with the provider, and what it answers is shown', async () => {
  const pending = transaction({ reconciliation: 'Waiting for the provider to confirm the payment.' });
  const { ready, view, calls, part, shown } = detailsScreen({ one: pending, check: completed });
  await ready;
  assert.equal(part('check').hidden, false);
  assert.ok(part('refund').hidden);

  await view.querySelector('[data-action=check]').fire('click');

  assert.deepEqual(calls.at(-1), ['check', pending]);
  assert.equal(shown('status').text, 'Completed');
  assert.ok(part('check').hidden);
  assert.equal(view.querySelector('[role=alert]').text, 'Verified by the server with the provider; access was granted.');
});

test('a refusal is shown on the page; a transaction without a reference says so; one that cannot be found is not available', async () => {
  const refused = detailsScreen({ one: completed, refund: apiError(409, 'Purchase cannot move from REFUNDED to REFUNDED') });
  const unpaid = detailsScreen({ one: transaction({ status: 'INITIATED', statusLabel: 'Initiated', reference: '' }) });
  const missing = detailsScreen({ one: apiError(404) });
  await Promise.all([refused.ready, unpaid.ready, missing.ready]);

  await refused.view.querySelector('[data-action=refund]').fire('click');

  assert.equal(refused.view.querySelector('[role=alert]').text, 'Purchase cannot move from REFUNDED to REFUNDED');
  assert.equal(unpaid.shown('heading').text, 'Transaction without a reference');
  assert.equal(unpaid.shown('crumb').text, 'No reference yet');
  assert.equal(missing.view.text, 'This transaction is not available. It may have been removed, or the link is incomplete.');
});

test('FR-046, FR-070, SRS 14.1: each purchase shows its student, item, amount and whether its access is active', async () => {
  const bought = [
    transaction({ status: 'COMPLETED', access: 'Active', active: true }),
    transaction({ id: 'p-4', status: 'REFUNDED', access: 'Removed (refunded)', active: false }),
  ];
  const list = el('tbody', { 'data-list': 'bought' });
  await bindPurchasesManagement(list, { transactions: fakeApi({ purchases: bought }).api, document: fakeDocument(list) });

  assert.deepEqual(list.querySelectorAll('tr').map(row => row.querySelectorAll('td').map(cell => cell.text)), [
    ['Amina (amina@school.ug)', 'Worked answers', 'UGX 15,000', 'Active'],
    ['Amina (amina@school.ug)', 'Worked answers', 'UGX 15,000', 'Removed (refunded)'],
  ]);
  assert.equal(list.querySelectorAll('a')[1].getAttribute('href'), `${DETAILS}?id=p-4`);
});

test('before anything is bought, the purchases list says so', async () => {
  const list = el('tbody', { 'data-list': 'bought' });
  await bindPurchasesManagement(list, { transactions: fakeApi({ purchases: [] }).api, document: fakeDocument(list) });

  assert.equal(list.text, 'Nothing has been bought yet.');
});

test('FR-049: each guide shows its subject and class, price and status; one not archived leads to where its price is changed', async () => {
  const prices = [
    { id: 'g-1', title: 'Worked answers', place: 'Mathematics • S4', price: 'UGX 15,000', status: 'PUBLISHED', statusLabel: 'Published', editable: true },
    { id: 'g-3', title: 'Old answers', place: 'Mathematics • S4', price: 'UGX 15,000', status: 'ARCHIVED', statusLabel: 'Archived', editable: false },
  ];
  const list = el('tbody', { 'data-list': 'prices' });
  await bindPricingManagement(list, { transactions: fakeApi({ pricing: prices }).api, document: fakeDocument(list) });

  const rows = list.querySelectorAll('tr');
  assert.deepEqual(rows.map(row => row.querySelectorAll('td').map(cell => cell.text)), [
    ['Worked answers', 'Mathematics • S4', 'UGX 15,000', 'Published'],
    ['Old answers', 'Mathematics • S4', 'UGX 15,000', 'Archived'],
  ]);
  assert.equal(rows[0].querySelector('a').getAttribute('href'), '/content/pages/admin-edit-guide/EditPremiumGuide.html?kind=premium-guides&id=g-1');
  assert.equal(rows[1].querySelector('a'), null, 'archived content is read-only');
});

test('without any premium guide, the price list says so', async () => {
  const list = el('tbody', { 'data-list': 'prices' });
  await bindPricingManagement(list, { transactions: fakeApi({ pricing: [] }).api, document: fakeDocument(list) });

  assert.equal(list.text, 'No premium guide has been added yet.');
});
