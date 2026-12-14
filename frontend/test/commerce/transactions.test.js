// The administrator's payment use cases (SRS 4.3, 14.1): transactions, refunds, purchases and prices.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createTransactions } from '../../src/commerce/application/transactions.js';
import { fakeApi } from '../fakes.js';
import { purchase } from './fixtures.js';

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
