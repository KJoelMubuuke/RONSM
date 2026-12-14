// The administrator's payment use cases (SRS 4.3, 14.1): transactions, refunds, purchases and prices.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createTransactions } from '../../src/commerce/application/transactions.js';
import { fakeApi } from '../fakes.js';
import { guide, levels, purchase, subjects } from './fixtures.js';

const amina = { id: 'u-1', contact: 'amina@school.ug', displayName: 'Amina' };

test('FR-068, SRS 14.1: every transaction, with the student who made it, newest first as the API gives them', async () => {
  const { api } = fakeApi({ transactions: [
    purchase({ id: 'p-2', status: 'PENDING', transactionReference: 'TEST-2', buyer: amina }),
    purchase({ buyer: { id: 'u-2', contact: 'brian@school.ug', displayName: null } }),
    purchase({ id: 'p-3', buyer: { id: 'u-3', contact: null, displayName: null } }),
  ] });

  const transactions = await createTransactions({ api }).all();

  assert.deepEqual(transactions.map(item => [item.id, item.student, item.reference, item.statusLabel]), [
    ['p-2', 'Amina (amina@school.ug)', 'TEST-2', 'Pending'],
    ['p-1', 'brian@school.ug', '', 'Initiated'],
    ['p-3', 'A deleted account', '', 'Initiated'],
  ]);
});

test('FR-050, FR-072: one transaction, with what the platform knows of its payment', async () => {
  const reconciliations = {
    INITIATED: 'Not paid yet: the provider has given no reference.',
    PENDING: 'Waiting for the provider to confirm the payment.',
    COMPLETED: 'Verified by the server with the provider; access was granted.',
    FAILED: 'Not confirmed by the provider, or paid a different amount: nothing was granted.',
    CANCELLED: 'Cancelled before payment: nothing was granted.',
    REFUNDED: 'Refunded: the access it paid for was removed.',
  };
  for (const [status, reconciliation] of Object.entries(reconciliations)) {
    const { api, calls } = fakeApi({ transaction: purchase({ status, buyer: amina }) });

    const transaction = await createTransactions({ api }).one('p-1');

    assert.deepEqual(calls, [['transaction', 'p-1']]);
    assert.equal(transaction.reconciliation, reconciliation, status);
    assert.equal(transaction.student, 'Amina (amina@school.ug)');
  }
});

test('FR-072, A-26: a refund made with the provider is recorded, and the transaction is read again', async () => {
  const { api, calls } = fakeApi({ refund: null, transaction: purchase({ status: 'REFUNDED', buyer: amina }) });

  const refunded = await createTransactions({ api }).refund({ id: 'p-1' });

  assert.deepEqual(calls, [['refund', 'p-1'], ['transaction', 'p-1']]);
  assert.equal(refunded.status, 'REFUNDED');
});

test('FR-072, SRS 12.2 step 14: an administrator asks the provider again about a pending payment', async () => {
  const { api, calls } = fakeApi({ check: null, transaction: purchase({ status: 'COMPLETED', buyer: amina }) });

  const checked = await createTransactions({ api }).check({ id: 'p-1' });

  assert.deepEqual(calls, [['check', 'p-1'], ['transaction', 'p-1']]);
  assert.equal(checked.status, 'COMPLETED');
});

test('FR-046, FR-070, FR-072: the purchases are the completed payments, with whether their access is still active', async () => {
  const { api } = fakeApi({ transactions: [
    purchase({ id: 'p-4', status: 'REFUNDED', transactionReference: 'TEST-4', completedAt: '2026-12-01T10:00:00Z', buyer: amina }),
    purchase({ id: 'p-3', status: 'PENDING', transactionReference: 'TEST-3', buyer: amina }),
    purchase({ id: 'p-2', status: 'COMPLETED', transactionReference: 'TEST-2', completedAt: '2026-12-02T10:00:00Z', buyer: amina }),
    purchase({ status: 'FAILED', transactionReference: 'TEST-1', buyer: amina }),
  ] });

  const purchases = await createTransactions({ api }).purchases();

  assert.deepEqual(purchases.map(item => [item.id, item.access, item.active]), [['p-4', 'Removed (refunded)', false], ['p-2', 'Active', true]]);
});

test('FR-049: every premium guide, in any status, with its subject, class, current price and status', async () => {
  const { api } = fakeApi({
    priced: [{ resource: guide(), origin: 'ORIGINAL' }, { resource: guide({ id: 'g-2', title: 'Draft answers', price: null, status: 'DRAFT' }) },
      { resource: guide({ id: 'g-3', title: 'Old answers', status: 'ARCHIVED' }) }],
    levels, subjects,
  });

  const prices = await createTransactions({ api }).pricing();

  assert.deepEqual(prices, [
    { id: 'g-1', title: 'Worked answers', place: 'Mathematics • S4', price: 'UGX 15,000', status: 'PUBLISHED', statusLabel: 'Published', editable: true },
    { id: 'g-2', title: 'Draft answers', place: 'Mathematics • S4', price: 'No price yet', status: 'DRAFT', statusLabel: 'Draft', editable: true },
    { id: 'g-3', title: 'Old answers', place: 'Mathematics • S4', price: 'UGX 15,000', status: 'ARCHIVED', statusLabel: 'Archived', editable: false },
  ]);
});
