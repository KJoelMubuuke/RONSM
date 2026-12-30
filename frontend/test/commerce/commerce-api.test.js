import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createCommerceApi } from '../../src/commerce/infrastructure/commerce-api.js';
import { recordingHttp } from '../fakes.js';

// Each port method and the request it makes: the payment endpoints in rest-api/README.md, the test provider
// (A-38), and the content and curriculum endpoints the payment screens read titles, prices and names from.
const requests = [
  ['options', [], ['get', '/api/payments/options']],
  ['start', ['premium-guides', 'g/1', 'MOBILE_MONEY'],
    ['post', '/api/purchases', { kind: 'premium-guides', id: 'g/1', method: 'MOBILE_MONEY' }]],
  ['history', [], ['get', '/api/purchases']],
  ['purchase', ['p/1'], ['get', '/api/purchases/p%2F1']],
  ['pay', ['p/1', 'TEST-1'], ['post', '/api/purchases/p%2F1/payment', { transactionReference: 'TEST-1' }]],
  ['check', ['p/1'], ['post', '/api/purchases/p%2F1/check']],
  ['cancel', ['p/1'], ['post', '/api/purchases/p%2F1/cancel']],
  ['chargeMobileMoney', [{ purchaseId: 'p-1', phoneNumber: '0771234567', network: 'MTN' }],
    ['post', '/api/mobile-money/charges', { purchaseId: 'p-1', phoneNumber: '0771234567', network: 'MTN' }]],
  ['startCardCheckout', [{ purchaseId: 'p-1' }], ['post', '/api/card/checkouts', { purchaseId: 'p-1' }]],
  ['startTestPayment', [{ amount: 5000, currency: 'UGX' }], ['post', '/api/test-payments', { amount: { amount: 5000, currency: 'UGX' } }]],
  ['settleTestPayment', ['TEST-1/2', 'SUCCEEDED'], ['post', '/api/test-payments/TEST-1%2F2', { outcome: 'SUCCEEDED' }]],
  ['transactions', [], ['get', '/api/admin/transactions']],
  ['transaction', ['p/1'], ['get', '/api/admin/transactions/p%2F1']],
  ['refund', ['p/1'], ['post', '/api/admin/transactions/p%2F1/refund']],
  ['lessonPasses', [], ['get', '/api/lesson-passes']],
  ['describe', ['premium-guides', 'g/1'], ['get', '/api/content/premium-guides/g%2F1']],
  ['priced', [], ['get', '/api/content/manage?type=PREMIUM_GUIDE']],
  ['levels', [], ['get', '/api/curriculum/levels']],
  ['subjects', [], ['get', '/api/curriculum/subjects']],
];

for (const [method, args, request] of requests) {
  test(`${method}(${JSON.stringify(args).slice(1, -1)}) calls ${request[0].toUpperCase()} ${request[1]}`, async () => {
    const { http, calls } = recordingHttp();

    const answer = await createCommerceApi(http)[method](...args);

    assert.deepEqual(calls, [request]);
    assert.equal(answer, 'answer');
  });
}

test('the adapter offers exactly the methods the use cases need', () => {
  const { http } = recordingHttp();
  assert.deepEqual(Object.keys(createCommerceApi(http)).sort(), [...new Set(requests.map(([method]) => method))].sort());
});
