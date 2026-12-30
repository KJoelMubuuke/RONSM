import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createCheckout, receiptOf } from '../../src/commerce/application/checkout.js';
import { fakeApi } from '../fakes.js';
import { guide, levels, purchase, subjects } from './fixtures.js';

test('FR-042, FR-064: before paying, the student sees what they buy, where it sits and its price', async () => {
  const { api, calls } = fakeApi({ describe: guide(), levels, subjects });

  const item = await createCheckout({ api }).item('premium-guides', 'g-1');

  assert.deepEqual(item, {
    kind: 'premium-guides', id: 'g-1', title: 'Worked answers', place: 'Mathematics • S4 • Individual Guide',
    price: 'UGX 15,000', premium: true,
  });
  assert.deepEqual(calls[0], ['describe', 'premium-guides', 'g-1']);
});

test('FR-020, FR-028: a free resource is not for sale', async () => {
  const { api } = fakeApi({ describe: guide({ type: 'LESSON', accessLevel: 'FREE', price: null }), levels, subjects });

  const item = await createCheckout({ api }).item('lessons', 'g-1');

  assert.equal(item.premium, false);
  assert.equal(item.price, null);
  assert.equal(item.place, 'Mathematics • S4 • Individual Lesson');
});

test('FR-065, A-38: the ways to pay that are switched on; in test mode they say that no money moves', async () => {
  const inTest = createCheckout({ api: fakeApi({ options: { methods: ['MOBILE_MONEY'], testMode: true, provider: 'test' } }).api });
  const off = createCheckout({ api: fakeApi({ options: { methods: [], testMode: false, provider: 'none' } }).api });

  assert.deepEqual(await inTest.options(), { testMode: true, provider: 'test', live: false, mobileMoney: false, card: false, methods: [{ value: 'MOBILE_MONEY', label: 'Mobile Money (test: no money moves)' }] });
  assert.deepEqual(await off.options(), { testMode: false, provider: 'none', live: false, mobileMoney: false, card: false, methods: [] });
});

test('FR-047, SRS 12.2 step 14: the student\'s earlier purchase of this resource, completed or still pending, is found', async () => {
  const history = [
    purchase({ id: 'p-3', resourceId: 'g-2', status: 'COMPLETED', transactionReference: 'TEST-3', completedAt: '2026-12-02T10:00:00Z' }),
    purchase({ id: 'p-2', status: 'PENDING', transactionReference: 'TEST-2' }),
    purchase({ id: 'p-4', status: 'REFUNDED', transactionReference: 'TEST-4', completedAt: '2026-11-02T10:00:00Z' }),
    purchase({ id: 'p-1', status: 'COMPLETED', transactionReference: 'TEST-1', completedAt: '2026-12-01T10:00:00Z' }),
  ];

  const earlier = await createCheckout({ api: fakeApi({ history }).api }).earlier('premium-guides', 'g-1');
  const none = await createCheckout({ api: fakeApi({ history: [] }).api }).earlier('premium-guides', 'g-1');

  assert.equal(earlier.owned.id, 'p-1');
  assert.equal(earlier.owned.completed, '01 Dec 2026');
  assert.equal(earlier.pending.id, 'p-2');
  assert.deepEqual(none, { owned: null, pending: null });
});

test('SRS 12.1 steps 4 to 7: buying records the price shown, then pays through the test provider, and is pending until it answers', async () => {
  const { api, calls } = fakeApi({
    start: purchase(),
    startTestPayment: { reference: 'TEST-9' },
    pay: purchase({ status: 'PENDING', transactionReference: 'TEST-9' }),
  });

  const receipt = await createCheckout({ api }).buy({ kind: 'premium-guides', id: 'g-1' }, 'MOBILE_MONEY', { testMode: true });

  assert.deepEqual(calls, [
    ['start', 'premium-guides', 'g-1', 'MOBILE_MONEY'],
    ['startTestPayment', { amount: 15000, currency: 'UGX' }],
    ['pay', 'p-1', 'TEST-9'],
  ]);
  assert.equal(receipt.id, 'p-1');
  assert.equal(receipt.status, 'PENDING');
  assert.equal(receipt.reference, 'TEST-9');
});

test('FR-065: without a way to pay that works, nothing is started', async () => {
  const { api, calls } = fakeApi();

  await assert.rejects(createCheckout({ api }).buy({ kind: 'premium-guides', id: 'g-1' }, 'MOBILE_MONEY', { testMode: false }),
    /Payments are not available yet/);
  assert.deepEqual(calls, []);
});

test('FR-050, FR-067: a receipt has the item, the amount, the way of paying, the reference, the status and the days', async () => {
  const { api, calls } = fakeApi({ purchase: purchase({ status: 'COMPLETED', transactionReference: 'TEST-1', completedAt: '2026-12-14T09:00:00Z' }) });

  const receipt = await createCheckout({ api }).receipt('p-1');

  assert.deepEqual(calls, [['purchase', 'p-1']]);
  assert.deepEqual(receipt, {
    id: 'p-1', kind: 'premium-guides', resourceId: 'g-1', noun: 'Guide', title: 'Worked answers', amount: 'UGX 15,000',
    method: 'Mobile Money', paidWith: 'MOBILE_MONEY', reference: 'TEST-1', status: 'COMPLETED', statusLabel: 'Completed',
    started: '14 Dec 2026', completed: '14 Dec 2026',
  });
});

test('SRS 12.2 step 14: checking asks the provider again through the server', async () => {
  const { api, calls } = fakeApi({ check: purchase({ status: 'PENDING', transactionReference: 'TEST-1' }) });

  const receipt = await createCheckout({ api }).check('p-1');

  assert.deepEqual(calls, [['check', 'p-1']]);
  assert.equal(receipt.status, 'PENDING');
});

test('A-38: the test provider is told how the payment ended, then the server asks it, as it would ask a real provider', async () => {
  const { api, calls } = fakeApi({ settleTestPayment: null, check: purchase({ status: 'COMPLETED', transactionReference: 'TEST-1' }) });

  const receipt = await createCheckout({ api }).simulate({ id: 'p-1', reference: 'TEST-1' }, 'SUCCEEDED');

  assert.deepEqual(calls, [['settleTestPayment', 'TEST-1', 'SUCCEEDED'], ['check', 'p-1']]);
  assert.equal(receipt.status, 'COMPLETED');
});

test('FR-068: the history is the student\'s purchases as receipts, newest first as the API gives them', async () => {
  const { api } = fakeApi({ history: [purchase({ id: 'p-2', status: 'PENDING', transactionReference: 'TEST-2' }), purchase()] });

  const history = await createCheckout({ api }).history();

  assert.deepEqual(history.map(item => [item.id, item.statusLabel, item.reference]), [['p-2', 'Pending', 'TEST-2'], ['p-1', 'Initiated', '']]);
});

test('A-43: with Flutterwave the page asks for the number and network; MTN or Airtel is guessed from the number', async () => {
  const live = createCheckout({ api: fakeApi({ options: { methods: ['MOBILE_MONEY'], testMode: false, provider: 'flutterwave' } }).api });
  assert.deepEqual(await live.options(), { testMode: false, provider: 'flutterwave', live: true, mobileMoney: true, card: false, methods: [{ value: 'MOBILE_MONEY', label: 'Mobile Money' }] });
  const checkout = createCheckout({ api: fakeApi().api });
  assert.equal(checkout.networkOf('0772 123456'), 'MTN');
  assert.equal(checkout.networkOf('+256 701 234567'), 'AIRTEL');
  assert.equal(checkout.networkOf('0751234567'), 'AIRTEL');
  assert.equal(checkout.networkOf('0391234567'), null);
});

test('A-43: any real provider, not only Flutterwave, gets the mobile money checkout; test and none do not', async () => {
  const optionsFor = async (provider, testMode = false, methods = ['MOBILE_MONEY']) =>
    (await createCheckout({ api: fakeApi({ options: { methods, testMode, provider } }).api }).options()).mobileMoney;

  assert.equal(await optionsFor('acme'), true);
  assert.equal(await optionsFor('test', true), false);
  assert.equal(await optionsFor('none', false, []), false);

  const { api, calls } = fakeApi({ start: purchase(), chargeMobileMoney: { purchaseId: 'p-1', redirect: null } });
  await createCheckout({ api }).buy({ kind: 'premium-guides', id: 'g-1' }, 'MOBILE_MONEY',
    { testMode: false, provider: 'acme', mobileMoney: true }, { phoneNumber: '0701234567', network: 'AIRTEL' });
  assert.deepEqual(calls.at(-1), ['chargeMobileMoney', { purchaseId: 'p-1', phoneNumber: '0701234567', network: 'AIRTEL' }]);
});

test('A-44: a provider that takes cards offers Card, which is bought on the provider\'s card page', async () => {
  const options = await createCheckout({ api: fakeApi({ options: { methods: ['MOBILE_MONEY', 'CARD'], testMode: false, provider: 'acme' } }).api }).options();
  assert.deepEqual(options, { testMode: false, provider: 'acme', live: true, mobileMoney: true, card: true,
    methods: [{ value: 'MOBILE_MONEY', label: 'Mobile Money' }, { value: 'CARD', label: 'Card (Visa or Mastercard)' }] });
  const testOptions = await createCheckout({ api: fakeApi({ options: { methods: ['MOBILE_MONEY', 'CARD'], testMode: true } }).api }).options();
  assert.equal(testOptions.live, false);
  assert.equal(testOptions.card, false, 'in test mode the test provider answers for every method');

  const { api, calls } = fakeApi({ start: purchase(), startCardCheckout: { purchaseId: 'p-1', redirect: 'https://pay.example/card/1' } });
  const started = await createCheckout({ api }).buy({ kind: 'premium-guides', id: 'g-1' }, 'CARD', options, {});

  assert.deepEqual(calls, [['start', 'premium-guides', 'g-1', 'CARD'], ['startCardCheckout', { purchaseId: 'p-1' }]]);
  assert.deepEqual(started, { id: 'p-1', redirect: 'https://pay.example/card/1' });
});

test('A-44: the receipt keeps the method\'s code, so Payment Processing can tell a card payment apart', () => {
  assert.equal(receiptOf(purchase({ method: 'CARD' })).paidWith, 'CARD');
  assert.equal(receiptOf(purchase({ method: 'CARD' })).method, 'Card (Visa or Mastercard)');
});

test('A-43: buying with Flutterwave records the price, starts the mobile money charge and gives Flutterwave\'s page', async () => {
  const { api, calls } = fakeApi({ start: purchase(), chargeMobileMoney: { purchaseId: 'p-1', redirect: 'https://checkout.example/1' } });

  const started = await createCheckout({ api }).buy({ kind: 'premium-guides', id: 'g-1' }, 'MOBILE_MONEY',
    { testMode: false, provider: 'flutterwave', mobileMoney: true }, { phoneNumber: '0771234567', network: 'MTN' });

  assert.deepEqual(calls, [
    ['start', 'premium-guides', 'g-1', 'MOBILE_MONEY'],
    ['chargeMobileMoney', { purchaseId: 'p-1', phoneNumber: '0771234567', network: 'MTN' }],
  ]);
  assert.deepEqual(started, { id: 'p-1', redirect: 'https://checkout.example/1' });
});

/** A-52: what GET /api/lesson-passes answers. */
const passes = (activeUntil = null) => ({
  offers: [
    { plan: 'DAILY', title: 'Daily lesson pass', days: 1, price: { amount: 1500, currency: 'UGX' } },
    { plan: 'WEEKLY', title: 'Weekly lesson pass', days: 7, price: { amount: 8000, currency: 'UGX' } },
    { plan: 'MONTHLY', title: 'Monthly lesson pass', days: 30, price: { amount: 25000, currency: 'UGX' } },
  ],
  activeUntil,
});

test('A-52: a lesson pass is bought like any item: its name, what it opens and for how long, its price, and the other passes', async () => {
  const { api, calls } = fakeApi({ lessonPasses: passes() });

  const item = await createCheckout({ api }).item('lesson-passes', 'WEEKLY');

  assert.deepEqual(item, {
    kind: 'lesson-passes', id: 'WEEKLY', title: 'Weekly lesson pass', place: 'Every premium lesson, in every class, for 7 days',
    price: 'UGX 8,000', premium: true, runningUntil: null,
    plans: [
      { id: 'DAILY', label: 'Daily lesson pass • UGX 1,500', current: false },
      { id: 'WEEKLY', label: 'Weekly lesson pass • UGX 8,000', current: true },
      { id: 'MONTHLY', label: 'Monthly lesson pass • UGX 25,000', current: false },
    ],
  });
  assert.deepEqual(calls, [['lessonPasses']]);
});

test('A-52: a pass bought while one runs says when the running one ends; a pass that does not exist is not for sale', async () => {
  const checkout = createCheckout({ api: fakeApi({ lessonPasses: passes('2026-12-21T08:00:00Z') }).api });

  assert.equal((await checkout.item('lesson-passes', 'DAILY')).runningUntil, '21 Dec 2026');
  assert.equal((await checkout.item('lesson-passes', 'DAILY')).place, 'Every premium lesson, in every class, for 1 day');
  assert.equal(await checkout.item('lesson-passes', 'YEARLY'), null);
});

test('A-52: passes add up, so a pass bought before does not stop another; one still being paid for does', async () => {
  const history = [
    purchase({ id: 'p-2', type: 'LESSON_PASS', resourceId: 'WEEKLY', status: 'COMPLETED', completedAt: '2026-12-01T10:00:00Z' }),
    purchase({ id: 'p-3', type: 'LESSON_PASS', resourceId: 'DAILY', status: 'PENDING', transactionReference: 'TEST-3' }),
  ];
  const checkout = createCheckout({ api: fakeApi({ history }).api });

  assert.deepEqual(await checkout.earlier('lesson-passes', 'WEEKLY'), { owned: null, pending: null });
  assert.equal((await checkout.earlier('lesson-passes', 'DAILY')).pending.id, 'p-3');
});

test('A-52: a lesson pass receipt names the pass', () => {
  const receipt = receiptOf(purchase({ type: 'LESSON_PASS', resourceId: 'WEEKLY', title: 'Weekly lesson pass' }));

  assert.equal(receipt.kind, 'lesson-passes');
  assert.equal(receipt.resourceId, 'WEEKLY');
  assert.equal(receipt.noun, 'Lesson Pass');
  assert.equal(receipt.title, 'Weekly lesson pass');
});
