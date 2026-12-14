// The administrator's payment screens (SRS 14.1): transactions, one transaction, purchases and prices.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindTransactionManagement } from '../../src/commerce/ui/transaction-screens.js';
import { el, fakeDocument } from '../dom.js';
import { fakeApi } from '../fakes.js';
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
