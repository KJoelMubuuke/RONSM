// The student's payment screens (SRS 12): confirming a purchase, following the payment, its outcome, and the history.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  bindPaymentCancelled, bindPaymentFailed, bindPaymentProcessing, bindPaymentSuccessful, bindPurchaseConfirmation,
  bindPurchaseHistory,
} from '../../src/commerce/ui/checkout-screens.js';
import { el, fakeDocument, recordingNavigate } from '../dom.js';
import { apiError, fakeApi } from '../fakes.js';
import { receipt } from './fixtures.js';

const PROCESSING = '/commerce/pages/payment-processing/PaymentProcessing.html';
const SUCCESSFUL = '/commerce/pages/payment-successful/PaymentSuccessful.html';
const FAILED = '/commerce/pages/payment-failed/PaymentFailed.html';
const CANCELLED = '/commerce/pages/payment-cancelled/PaymentCancelled.html';
const CONFIRMATION = '/commerce/pages/purchase-confirmation/PurchaseConfirmation.html';
const item = (changes = {}) => ({
  kind: 'premium-guides', id: 'g-1', title: 'Worked answers', place: 'Mathematics • S4 • Individual Guide',
  price: 'UGX 15,000', premium: true, ...changes,
});
const testMode = { testMode: true, methods: [{ value: 'MOBILE_MONEY', label: 'Mobile Money (test: no money moves)' }] };

/** The checkout use cases, answering as given; every call is recorded. */
const fakeCheckout = (answers = {}) => fakeApi({
  item: item(), options: testMode, earlier: { owned: null, pending: null }, buy: receipt(), receipt: receipt(),
  check: receipt(), simulate: (_, outcome) => receipt({ status: outcome === 'SUCCEEDED' ? 'COMPLETED' : 'FAILED' }), ...answers,
});

/** As on the page: the item, the ways to pay, an earlier purchase's note, Cancel and Proceed. */
function confirmationScreen(checkout, query = { kind: 'premium-guides', id: 'g-1' }) {
  const slot = (tag, name) => el(tag, { 'data-checkout': name });
  const form = el('form', { 'data-form': 'checkout', method: 'post' },
    el('div', { 'data-list': 'methods' }),
    el('div', { 'data-part': 'mobile-money', hidden: '' }, el('input', { name: 'phoneNumber' }),
      el('select', { name: 'network' }, el('option', { value: 'MTN' }), el('option', { value: 'AIRTEL' }))),
    el('div', { 'data-part': 'card', hidden: '' }),
    el('div', { 'data-part': 'earlier', hidden: '' }, slot('p', 'earlier'), slot('a', 'earlier-link')),
    slot('a', 'cancel'),
    el('button', { type: 'submit', 'data-checkout': 'proceed' }));
  const view = el('section', { 'data-view': 'checkout' }, slot('p', 'title'), slot('p', 'place'), slot('span', 'price'), form);
  const document = fakeDocument(view);
  const { navigate, visited } = recordingNavigate();
  const ready = bindPurchaseConfirmation(view, { checkout, ...query, document, navigate });
  const shown = name => view.querySelector(`[data-checkout=${name}]`);
  return { view, form, ready, visited, shown, part: name => view.querySelector(`[data-part=${name}]`) };
}

test('FR-042, FR-064, FR-065: the page shows the item, its place and price, and the ways to pay, the first one chosen', async () => {
  const { api: checkout, calls } = fakeCheckout();
  const { ready, shown, form } = confirmationScreen(checkout);
  await ready;

  assert.deepEqual(calls.map(([name]) => name).sort(), ['earlier', 'item', 'options']);
  assert.equal(shown('title').text, 'Worked answers');
  assert.equal(shown('place').text, 'Mathematics • S4 • Individual Guide');
  assert.equal(shown('price').text, 'UGX 15,000');
  assert.equal(shown('proceed').text, 'Proceed to Payment • UGX 15,000');
  const [choice] = form.querySelectorAll('input[name=method]');
  assert.equal(choice.getAttribute('type'), 'radio');
  assert.equal(choice.value, 'MOBILE_MONEY');
  assert.equal(choice.checked, true);
  assert.equal(form.querySelector('[data-list=methods]').text, 'Mobile Money (test: no money moves)');
  assert.equal(shown('cancel').getAttribute('href'), '/commerce/pages/payment-cancelled/PaymentCancelled.html?kind=premium-guides&id=g-1');
  assert.ok(shown('proceed').hidden === false && shown('proceed').disabled === false);
});

test('SRS 12.1: proceeding buys with the chosen way to pay and goes to the payment\'s page', async () => {
  const { api: checkout, calls } = fakeCheckout();
  const { ready, form, visited } = confirmationScreen(checkout);
  await ready;

  await form.fire('submit');

  assert.deepEqual(calls.at(-1), ['buy', item(), 'MOBILE_MONEY', testMode, { phoneNumber: '', network: '' }]);
  assert.deepEqual(visited, [`${PROCESSING}?purchase=p-1`]);
});

test('SRS 12.2: a refusal is shown on the page and the student stays on it', async () => {
  const { api: checkout } = fakeCheckout({ buy: apiError(409, 'An earlier payment is still pending') });
  const { ready, form, visited } = confirmationScreen(checkout);
  await ready;

  await form.fire('submit');

  assert.equal(form.querySelector('[role=alert]').text, 'An earlier payment is still pending');
  assert.deepEqual(visited, []);
});

test('FR-065: when no way to pay is switched on, the page says so and cannot proceed', async () => {
  const { api: checkout } = fakeCheckout({ options: { testMode: false, methods: [] } });
  const { ready, form, shown } = confirmationScreen(checkout);
  await ready;

  assert.equal(form.querySelector('[data-list=methods]').text, 'Payments are not available yet. Please try again later.');
  assert.equal(shown('proceed').disabled, true);
});

test('FR-047: what the student already bought is not sold again; the page leads to it', async () => {
  const { api: checkout } = fakeCheckout({ earlier: { owned: receipt({ status: 'COMPLETED', completed: '01 Dec 2026' }), pending: null } });
  const { ready, shown, part } = confirmationScreen(checkout);
  await ready;

  assert.equal(part('earlier').hidden, false);
  assert.equal(shown('earlier').text, 'You bought “Worked answers” on 01 Dec 2026.');
  assert.equal(shown('earlier-link').text, 'Open it');
  assert.equal(shown('earlier-link').getAttribute('href'), '/content/pages/premium-guide-details/PremiumGuideDetails.html?id=g-1');
  assert.equal(shown('proceed').hidden, true);
});

test('SRS 12.2 step 14: while an earlier payment is pending, the student follows it instead of paying twice', async () => {
  const { api: checkout } = fakeCheckout({ earlier: { owned: null, pending: receipt({ id: 'p-2' }) } });
  const { ready, shown, part } = confirmationScreen(checkout);
  await ready;

  assert.equal(part('earlier').hidden, false);
  assert.equal(shown('earlier').text, 'A payment for “Worked answers” is still being confirmed.');
  assert.equal(shown('earlier-link').text, 'See its status');
  assert.equal(shown('earlier-link').getAttribute('href'), `${PROCESSING}?purchase=p-2`);
  assert.equal(shown('proceed').hidden, true);
});

test('a free item, a missing one, or a link without its kind and id is not for sale', async () => {
  const free = confirmationScreen(fakeCheckout({ item: item({ premium: false, price: null }) }).api);
  const missing = confirmationScreen(fakeCheckout({ item: apiError(404) }).api);
  const { api: checkout, calls } = fakeCheckout();
  const incomplete = confirmationScreen(checkout, {});
  await Promise.all([free.ready, missing.ready, incomplete.ready]);

  assert.equal(free.view.text, '“Worked answers” is free, so there is nothing to buy.');
  assert.equal(missing.view.text, 'This item is not available. It may have been removed, or the link is incomplete.');
  assert.equal(incomplete.view.text, 'This item is not available. It may have been removed, or the link is incomplete.');
  assert.deepEqual(calls, []);
});

/** As on the page: the status, the item, the reference, the test provider's two answers and Check again. */
function processingScreen(checkout, purchase = 'p-1', extra = {}) {
  const slot = name => el('p', { 'data-payment': name });
  const view = el('section', { 'data-view': 'processing' }, slot('status'), slot('item'), slot('reference'), slot('instructions'),
    el('div', { 'data-part': 'simulate', hidden: '' },
      el('button', { type: 'button', 'data-outcome': 'SUCCEEDED' }), el('button', { type: 'button', 'data-outcome': 'FAILED' })),
    el('div', { 'data-part': 'check', hidden: '' }, el('button', { type: 'button', 'data-action': 'check' })));
  const document = fakeDocument(view);
  const { navigate, visited } = recordingNavigate();
  const ready = bindPaymentProcessing(view, { checkout, purchase, document, navigate, ...extra });
  const shown = name => view.querySelector(`[data-payment=${name}]`);
  return { view, ready, visited, shown, part: name => view.querySelector(`[data-part=${name}]`) };
}

test('SRS 12.3: a pending payment shows its status, item and reference; in test mode the provider\'s answer is chosen here', async () => {
  const { api: checkout, calls } = fakeCheckout();
  const { ready, shown, part } = processingScreen(checkout);
  await ready;

  assert.deepEqual(calls.map(([name]) => name).sort(), ['options', 'receipt']);
  assert.deepEqual(calls.find(([name]) => name === 'receipt'), ['receipt', 'p-1']);
  assert.equal(shown('status').text, 'Status: Pending Verification');
  assert.equal(shown('item').text, 'Worked answers • UGX 15,000');
  assert.equal(shown('reference').text, 'Transaction Reference: TEST-1');
  assert.equal(part('simulate').hidden, false);
  assert.ok(part('check').hidden, 'the test provider answers only when told to');
});

test('A-38: the test provider confirming the payment leads to the purchase\'s confirmation; declining it, to the failure', async () => {
  for (const [outcome, page] of [['SUCCEEDED', SUCCESSFUL], ['FAILED', FAILED]]) {
    const { api: checkout, calls } = fakeCheckout();
    const { ready, view, visited } = processingScreen(checkout);
    await ready;

    await view.querySelector(`[data-outcome=${outcome}]`).fire('click');

    assert.deepEqual(calls.at(-1), ['simulate', receipt(), outcome]);
    assert.deepEqual(visited, [`${page}?purchase=p-1`]);
  }
});

test('SRS 12.2 step 14: with a real provider the student asks again; while it is still pending the page says so', async () => {
  const { api: checkout, calls } = fakeCheckout({ options: { testMode: false, methods: [{ value: 'MOBILE_MONEY', label: 'Mobile Money' }] } });
  const { ready, view, part, visited } = processingScreen(checkout);
  await ready;
  assert.ok(part('simulate').hidden);
  assert.equal(part('check').hidden, false);

  await view.querySelector('[data-action=check]').fire('click');

  assert.deepEqual(calls.at(-1), ['check', 'p-1']);
  assert.equal(view.querySelector('[role=alert]').text, 'The provider has not confirmed this payment yet. Please check again in a minute.');
  assert.deepEqual(visited, []);
});

test('a refusal is shown on the page and the buttons work again', async () => {
  const { api: checkout } = fakeCheckout({ simulate: apiError(409, 'Test payment TEST-1 has already ended') });
  const { ready, view, visited } = processingScreen(checkout);
  await ready;
  const button = view.querySelector('[data-outcome=SUCCEEDED]');

  await button.fire('click');

  assert.equal(view.querySelector('[role=alert]').text, 'Test payment TEST-1 has already ended');
  assert.equal(button.disabled, false);
  assert.deepEqual(visited, []);
});

test('a payment that has already ended goes straight to its outcome; one never started goes back to the item', async () => {
  const ends = [
    ['COMPLETED', `${SUCCESSFUL}?purchase=p-1`], ['FAILED', `${FAILED}?purchase=p-1`],
    ['CANCELLED', `${CANCELLED}?kind=premium-guides&id=g-1`], ['INITIATED', `${CONFIRMATION}?kind=premium-guides&id=g-1`],
  ];
  for (const [status, page] of ends) {
    const { ready, visited } = processingScreen(fakeCheckout({ receipt: receipt({ status }) }).api);
    await ready;

    assert.deepEqual(visited, [page], status);
  }
});

test('a refunded payment says so; a payment that cannot be found, or a link without one, is not available', async () => {
  const refunded = processingScreen(fakeCheckout({ receipt: receipt({ status: 'REFUNDED' }) }).api);
  const missing = processingScreen(fakeCheckout({ receipt: apiError(404) }).api);
  const { api: checkout, calls } = fakeCheckout();
  const incomplete = processingScreen(checkout, '');
  await Promise.all([refunded.ready, missing.ready, incomplete.ready]);

  assert.equal(refunded.view.text, 'This payment for “Worked answers” was refunded.');
  assert.equal(missing.view.text, 'This payment is not available. It may have been removed, or the link is incomplete.');
  assert.equal(incomplete.view.text, 'This payment is not available. It may have been removed, or the link is incomplete.');
  assert.deepEqual(calls, []);
});

/** As on the page: what was bought, the amount, the reference, and the ways to it and to the library. */
function successfulScreen(checkout, purchase = 'p-1') {
  const slot = (tag, name) => el(tag, { 'data-receipt': name });
  const view = el('section', { 'data-view': 'successful' }, slot('span', 'noun'), slot('span', 'title'), slot('span', 'amount'),
    slot('span', 'reference'), slot('a', 'open'), el('a', { href: '/learning/pages/my-library/MyLibrary.html' }, 'Go to My Library'));
  const document = fakeDocument(view);
  const { navigate, visited } = recordingNavigate();
  const ready = bindPaymentSuccessful(view, { checkout, purchase, document, navigate });
  return { view, ready, visited, shown: name => view.querySelector(`[data-receipt=${name}]`) };
}

test('FR-046, FR-067, SRS 12.1: a completed payment shows what was bought, the amount and the reference, and leads to it', async () => {
  const { api: checkout, calls } = fakeCheckout({ receipt: receipt({ status: 'COMPLETED', completed: '14 Dec 2026' }) });
  const { ready, shown } = successfulScreen(checkout);
  await ready;

  assert.deepEqual(calls, [['receipt', 'p-1']]);
  assert.equal(shown('noun').text, 'Guide:');
  assert.equal(shown('title').text, 'Worked answers');
  assert.equal(shown('amount').text, 'UGX 15,000');
  assert.equal(shown('reference').text, 'TEST-1');
  assert.equal(shown('open').text, 'Open Guide');
  assert.equal(shown('open').getAttribute('href'), '/content/pages/premium-guide-details/PremiumGuideDetails.html?id=g-1');
});

test('a payment that is not completed is shown on its own page, not as a success', async () => {
  for (const [status, page] of [['PENDING', `${PROCESSING}?purchase=p-1`], ['FAILED', `${FAILED}?purchase=p-1`]]) {
    const { ready, visited } = successfulScreen(fakeCheckout({ receipt: receipt({ status }) }).api);
    await ready;

    assert.deepEqual(visited, [page], status);
  }
  const missing = successfulScreen(fakeCheckout({ receipt: apiError(404) }).api);
  await missing.ready;
  assert.equal(missing.view.text, 'This payment is not available. It may have been removed, or the link is incomplete.');
});

/** As on the page: what happened, the reference, Retry Payment and Help and Support. */
function failedScreen(checkout, purchase = 'p-1') {
  const slot = (tag, name) => el(tag, { 'data-receipt': name });
  const view = el('section', { 'data-view': 'failed' }, slot('p', 'explanation'), slot('p', 'reference'), slot('a', 'retry'),
    el('a', { href: '/support/pages/help-support/HelpAndSupport.html' }, 'Help & Support'));
  const document = fakeDocument(view);
  const { navigate, visited } = recordingNavigate();
  const ready = bindPaymentFailed(view, { checkout, purchase, document, navigate });
  return { view, ready, visited, shown: name => view.querySelector(`[data-receipt=${name}]`) };
}

test('SRS 12.2, FR-069, FR-071: a failed payment says that nothing was granted, gives its reference, and the student may retry', async () => {
  const { api: checkout } = fakeCheckout({ receipt: receipt({ status: 'FAILED' }) });
  const { ready, shown } = failedScreen(checkout);
  await ready;

  assert.equal(shown('explanation').text, 'Your payment for “Worked answers” was not confirmed, so you do not have access to it yet. '
    + 'If money left your account, report it under Help and Support with the reference below.');
  assert.equal(shown('reference').text, 'Reference: TEST-1');
  assert.equal(shown('retry').getAttribute('href'), `${CONFIRMATION}?kind=premium-guides&id=g-1`);
});

test('a payment that did not fail is shown on its own page', async () => {
  for (const [status, page] of [['COMPLETED', `${SUCCESSFUL}?purchase=p-1`], ['PENDING', `${PROCESSING}?purchase=p-1`]]) {
    const { ready, visited } = failedScreen(fakeCheckout({ receipt: receipt({ status }) }).api);
    await ready;

    assert.deepEqual(visited, [page], status);
  }
});

test('SRS 12.3: after cancelling, the page leads back to the item; without one, to the premium guides', () => {
  const cases = [
    [{ kind: 'premium-guides', id: 'g-1' }, 'Return to Guide Details', '/content/pages/premium-guide-details/PremiumGuideDetails.html?id=g-1'],
    [{ kind: 'lessons', id: 'l-1' }, 'Return to Lesson Details', '/content/pages/lesson-details/LessonDetails.html?id=l-1'],
    [{}, 'Browse Premium Guides', '/content/pages/premium-guides-catalogue/PremiumGuidesCatalogue.html'],
  ];
  for (const [query, text, href] of cases) {
    const back = el('a', { 'data-cancelled': 'back' });
    const view = el('section', { 'data-view': 'cancelled' }, back);

    bindPaymentCancelled(view, { ...query, document: fakeDocument(view) });

    assert.equal(back.text, text);
    assert.equal(back.getAttribute('href'), href);
  }
});

test('FR-050, FR-068: the history shows each purchase\'s day, item, amount, reference and status, as text', async () => {
  const history = [
    receipt({ id: 'p-2', status: 'PENDING', statusLabel: 'Pending', reference: 'TEST-2' }),
    receipt({ status: 'COMPLETED', statusLabel: 'Completed', title: '<b>Worked</b>' }),
    receipt({ id: 'p-3', status: 'CANCELLED', statusLabel: 'Cancelled', reference: '' }),
  ];
  const list = el('tbody', { 'data-list': 'purchases' });
  await bindPurchaseHistory(list, { checkout: fakeCheckout({ history }).api, document: fakeDocument(list) });

  const rows = list.querySelectorAll('tr');
  assert.deepEqual(rows.map(row => row.querySelectorAll('td').map(cell => cell.text)), [
    ['14 Dec 2026', 'Worked answers', 'UGX 15,000', 'TEST-2', 'Pending'],
    ['14 Dec 2026', '<b>Worked</b>', 'UGX 15,000', 'TEST-1', 'Completed'],
    ['14 Dec 2026', 'Worked answers', 'UGX 15,000', '—', 'Cancelled'],
  ]);
  assert.equal(rows[1].querySelector('a').getAttribute('href'), '/content/pages/premium-guide-details/PremiumGuideDetails.html?id=g-1');
  const [, follow] = rows[0].querySelectorAll('a');
  assert.equal(follow.getAttribute('href'), `${PROCESSING}?purchase=p-2`, 'a pending payment leads to where it is followed');
});

test('a student who has bought nothing is told so', async () => {
  const list = el('tbody', { 'data-list': 'purchases' });
  await bindPurchaseHistory(list, { checkout: fakeCheckout({ history: [] }).api, document: fakeDocument(list) });

  assert.equal(list.text, 'You have not bought anything yet.');
  assert.equal(list.querySelector('td').getAttribute('colspan'), '5');
});

const flutterwave = { testMode: false, provider: 'flutterwave', live: true, mobileMoney: true, card: false, methods: [{ value: 'MOBILE_MONEY', label: 'Mobile Money' }] };
const both = { testMode: false, provider: 'acme', live: true, mobileMoney: true, card: true,
  methods: [{ value: 'MOBILE_MONEY', label: 'Mobile Money' }, { value: 'CARD', label: 'Card (Visa or Mastercard)' }] };

test('A-44: choosing Card hides the Mobile Money number, says where the card is typed, and opens the card page', async () => {
  const { api: checkout, calls } = fakeCheckout({ options: both, buy: { id: 'p-1', redirect: 'https://pay.example/card/1' } });
  const { ready, form, visited, part } = confirmationScreen(checkout);
  await ready;
  const [mobileMoney, card] = form.querySelectorAll('[name=method]');
  assert.equal(part('mobile-money').hidden, false, 'Mobile Money is chosen first');
  assert.equal(part('card').hidden, true);

  mobileMoney.checked = false;
  card.checked = true;
  await card.fire('change');

  assert.equal(part('mobile-money').hidden, true);
  assert.equal(form.querySelector('[name=phoneNumber]').required, false, 'no number is needed for a card');
  assert.equal(part('card').hidden, false);
  await form.fire('submit');
  assert.equal(calls.at(-1)[2], 'CARD');
  assert.deepEqual(visited, ['https://pay.example/card/1']);
});

test('A-44: Payment Processing follows a card payment by itself once the provider sends the student back', async () => {
  const { api: checkout } = fakeCheckout({ options: both, receipt: receipt({ paidWith: 'CARD', method: 'Card (Visa or Mastercard)' }) });
  const ticks = [];
  const { ready, view } = processingScreen(checkout, 'p-1', { every: (tick) => { ticks.push(tick); return 1; } });
  await ready;

  assert.match(view.querySelector('[data-payment=instructions]').text, /card/i);
  assert.doesNotMatch(view.querySelector('[data-payment=instructions]').text, /PIN/);
  assert.equal(ticks.length, 1, 'it asks the provider every few seconds');
});

test('A-43: with mobile money the page asks for the number, guesses the network, and opens Flutterwave\'s page', async () => {
  const { api: checkout, calls } = fakeCheckout({ options: flutterwave, networkOf: number => (number.startsWith('070') ? 'AIRTEL' : null),
    buy: { id: 'p-1', redirect: 'https://checkout.example/1' } });
  const { ready, form, visited } = confirmationScreen(checkout);
  await ready;
  const phone = form.querySelector('[name=phoneNumber]');
  const network = form.querySelector('[name=network]');
  assert.equal(form.querySelector('[data-part=mobile-money]').hidden, false);
  assert.equal(phone.required, true);

  phone.value = '0701234567';
  await phone.fire('input');
  assert.equal(network.value, 'AIRTEL');
  await form.fire('submit');

  assert.deepEqual(calls.at(-1), ['buy', item(), 'MOBILE_MONEY', flutterwave, { phoneNumber: '0701234567', network: 'AIRTEL' }]);
  assert.deepEqual(visited, ['https://checkout.example/1']);
});

test('A-43: when the PIN prompt goes straight to the phone, the student waits on Payment Processing', async () => {
  const { api: checkout } = fakeCheckout({ options: flutterwave, networkOf: () => 'MTN', buy: { id: 'p-1', redirect: null } });
  const { ready, form, visited } = confirmationScreen(checkout);
  await ready;
  form.querySelector('[name=phoneNumber]').value = '0771234567';

  await form.fire('submit');

  assert.deepEqual(visited, [`${PROCESSING}?purchase=p-1`]);
});

test('A-43: Payment Processing asks the provider again by itself while the student confirms on their phone', async () => {
  let answers = 0;
  const { api: checkout, calls } = fakeCheckout({ options: flutterwave,
    check: () => receipt({ status: ++answers < 2 ? 'PENDING' : 'COMPLETED' }) });
  const ticks = [];
  const { ready, visited, view } = processingScreen(checkout, 'p-1', { every: (tick) => { ticks.push(tick); return 1; } });
  await ready;
  assert.match(view.querySelector('[data-payment=instructions]').text, /Mobile Money PIN/);

  await ticks[0]();
  assert.deepEqual(visited, []);
  await ticks[0]();
  assert.deepEqual(calls.filter(([name]) => name === 'check').length, 2);
  assert.deepEqual(visited, [`${SUCCESSFUL}?purchase=p-1`]);
});

test('A-52: a lesson pass\'s page offers the other passes too, the chosen one marked', async () => {
  const plans = [
    { id: 'DAILY', label: 'Daily lesson pass • UGX 1,500', current: false },
    { id: 'WEEKLY', label: 'Weekly lesson pass • UGX 8,000', current: true },
  ];
  const { api: checkout } = fakeCheckout({ item: item({ kind: 'lesson-passes', id: 'WEEKLY', title: 'Weekly lesson pass', plans, runningUntil: '21 Dec 2026' }) });
  const { view, ready } = confirmationScreen(checkout, { kind: 'lesson-passes', id: 'WEEKLY' });
  const list = el('div', { 'data-list': 'plans' });
  view.append(el('div', { 'data-part': 'plans', hidden: '' }, list), el('p', { 'data-checkout': 'running' }));
  await ready;

  const links = list.querySelectorAll('a');
  assert.equal(view.querySelector('[data-part=plans]').hidden, false);
  assert.deepEqual(links.map(link => link.text), ['Daily lesson pass • UGX 1,500', 'Weekly lesson pass • UGX 8,000']);
  assert.equal(links[0].getAttribute('href'), `${CONFIRMATION}?kind=lesson-passes&id=DAILY`);
  assert.equal(links[1].getAttribute('aria-current'), 'page');
  assert.equal(view.querySelector('[data-checkout=running]').text,
    'Your lesson pass runs until 21 Dec 2026. This one starts when it ends, so no day is lost.');
});

test('A-52: a premium lesson is not sold on its own; its page says a lesson pass opens it', async () => {
  const { api: checkout } = fakeCheckout({ item: item({ kind: 'lessons', id: 'l-1', title: 'Vectors' }) });
  const { view, ready } = confirmationScreen(checkout, { kind: 'lessons', id: 'l-1' });
  await ready;

  assert.match(view.text, /“Vectors” opens with a lesson pass/);
  assert.equal(view.querySelector('a').getAttribute('href'), `${CONFIRMATION}?kind=lesson-passes&id=DAILY`);
});

test('A-52: a paid lesson pass leads to the lessons; cancelling one leads back to them too', async () => {
  const { api: checkout } = fakeCheckout({ receipt: receipt({ status: 'COMPLETED', kind: 'lesson-passes', resourceId: 'WEEKLY', noun: 'Lesson Pass', title: 'Weekly lesson pass' }) });
  const { ready, shown } = successfulScreen(checkout);
  await ready;

  assert.equal(shown('noun').text, 'Lesson Pass:');
  assert.equal(shown('open').text, 'Browse Lessons');
  assert.equal(shown('open').getAttribute('href'), '/content/pages/lessons-catalogue/LessonsCatalogue.html');

  const back = el('a', { 'data-cancelled': 'back' });
  const view = el('section', { 'data-view': 'cancelled' }, back);
  bindPaymentCancelled(view, { kind: 'lesson-passes', id: 'WEEKLY', document: fakeDocument(view) });
  assert.equal(back.text, 'Browse Lessons');
  assert.equal(back.getAttribute('href'), '/content/pages/lessons-catalogue/LessonsCatalogue.html');
});
