// Binds the student's payment screens (SRS 12) to the checkout use cases: confirming a purchase, following the
// payment, its outcome, and the purchase history. Everything from the API is written as text.
import { onSubmit, showMessage } from '../../shared/ui/forms.js';
import { address, element, found, link, notAvailable, say, slots, write } from '../../shared/ui/elements.js';
import { cell, emptyRow, linkTo, statusPill } from './commerce-elements.js';

export const PAGES = Object.freeze({
  confirmation: '/commerce/pages/purchase-confirmation/PurchaseConfirmation.html',
  processing: '/commerce/pages/payment-processing/PaymentProcessing.html',
  successful: '/commerce/pages/payment-successful/PaymentSuccessful.html',
  failed: '/commerce/pages/payment-failed/PaymentFailed.html',
  cancelled: '/commerce/pages/payment-cancelled/PaymentCancelled.html',
});

/** The page of each kind of resource a student can buy. */
const DETAILS = {
  lessons: '/content/pages/lesson-details/LessonDetails.html',
  materials: '/content/pages/material-details/MaterialDetails.html',
  'premium-guides': '/content/pages/premium-guide-details/PremiumGuideDetails.html',
};
/** A-52: a lesson pass opens the lessons, so its pages lead there. */
const PASSES = 'lesson-passes';
const LESSONS = '/content/pages/lessons-catalogue/LessonsCatalogue.html';
export const detailsOf = (kind, id) => (kind === PASSES ? LESSONS : DETAILS[kind] ? address(DETAILS[kind], { id }) : null);
const NOUNS = { lessons: 'Lesson', materials: 'Material', 'premium-guides': 'Guide' };
/** A-52: premium lessons open with a lesson pass; the shortest is offered first and the page offers the others. */
export const LESSON_PASS = address(PAGES.confirmation, { kind: PASSES, id: 'DAILY' });

/** A-52: the other passes, each a link to its own page; the one on this page is marked. */
function showPlans(view, document, plans) {
  const part = view.querySelector('[data-part=plans]');
  const list = view.querySelector('[data-list=plans]');
  if (!part || !list || !plans) return;
  list.replaceChildren(...plans.map(plan => {
    const choice = element(document, 'a', plan.current
      ? 'p-gutter-md rounded border-2 border-primary bg-surface-blue-tint font-label text-label-lg text-primary'
      : 'p-gutter-md rounded border border-outline-subtle font-label text-label-lg text-secondary-blue hover:bg-surface-blue-tint', plan.label);
    choice.setAttribute('href', address(PAGES.confirmation, { kind: PASSES, id: plan.id }));
    if (plan.current) choice.setAttribute('aria-current', 'page');
    return choice;
  }));
  part.hidden = false;
}

/** One way to pay, as a radio button with its label. */
function methodChoice(document, { value, label }, first) {
  const input = element(document, 'input', 'text-primary');
  input.setAttribute('type', 'radio');
  input.setAttribute('name', 'method');
  input.value = value;
  input.checked = first;
  const choice = element(document, 'label', 'flex items-center gap-2 p-gutter-md rounded border-2 border-primary bg-surface-blue-tint cursor-pointer');
  choice.append(input, element(document, 'span', 'font-label text-label-lg text-primary', label));
  return choice;
}

/**
 * Purchase Confirmation (FR-042, FR-044, FR-064, FR-065, SRS 12.1): the item, its place and price, and the ways to pay.
 * Proceeding buys and goes to the payment's page. What the student already has, or is still paying for, is not
 * offered again (FR-047, SRS 12.2 step 14).
 */
export async function bindPurchaseConfirmation(view, { checkout, kind, id, document, navigate }) {
  const item = kind && id ? await found(() => checkout.item(kind, id)) : null;
  if (!item) return say(view, document, notAvailable('item'));
  if (kind === 'lessons' && item.premium) return lessonsOpenWithAPass(view, document, item);
  if (!item.premium) return say(view, document, `“${item.title}” is free, so there is nothing to buy.`);
  const [options, earlier] = await Promise.all([checkout.options(), checkout.earlier(kind, id)]);

  const slot = slots(view, document, 'checkout');
  write(slot('title'), item.title);
  write(slot('place'), item.place);
  write(slot('price'), item.price);
  write(slot('proceed'), `Proceed to Payment • ${item.price}`);
  link(slot('cancel'), address(PAGES.cancelled, { kind, id }));
  showPlans(view, document, item.plans);
  if (item.runningUntil) write(slot('running'), `Your lesson pass runs until ${item.runningUntil}. This one starts when it ends, so no day is lost.`);
  const proceed = slot('proceed');

  const methods = view.querySelector('[data-list=methods]');
  if (options.methods.length === 0) {
    methods.replaceChildren(element(document, 'p', 'font-body text-body-md text-text-muted', 'Payments are not available yet. Please try again later.'));
    proceed.disabled = true;
  } else {
    methods.replaceChildren(...options.methods.map((method, index) => methodChoice(document, method, index === 0)));
  }

  const note = earlier.owned
    ? [`You bought “${item.title}” on ${earlier.owned.completed}.`, 'Open it', detailsOf(kind, id)]
    : earlier.pending && [`A payment for “${item.title}” is still being confirmed.`, 'See its status',
      address(PAGES.processing, { purchase: earlier.pending.id })];
  if (note) {
    write(slot('earlier'), note[0]);
    write(slot('earlier-link'), note[1]);
    link(slot('earlier-link'), note[2]);
    view.querySelector('[data-part=earlier]').hidden = false;
    proceed.hidden = true;
    return;
  }

  const form = view.querySelector('form[data-form=checkout]');
  const mobileMoney = form.querySelector('[data-part=mobile-money]');
  const card = form.querySelector('[data-part=card]');
  const phone = form.querySelector('[name=phoneNumber]');
  if (mobileMoney && options.mobileMoney) {
    const network = form.querySelector('[name=network]');
    phone.addEventListener('input', async () => {
      const guessed = await checkout.networkOf(phone.value);
      if (guessed) network.value = guessed;
    });
  }
  // A-43, A-44: the number is asked for Mobile Money only; a card is typed on the provider's own page
  const showChosen = () => {
    const chosen = [...form.querySelectorAll('[name=method]')].find(choice => choice.checked)?.value;
    const payingByMobileMoney = options.mobileMoney && chosen === 'MOBILE_MONEY';
    if (mobileMoney) mobileMoney.hidden = !payingByMobileMoney;
    if (phone) phone.required = payingByMobileMoney;
    if (card) card.hidden = !(options.card && chosen === 'CARD');
  };
  form.querySelectorAll('[name=method]').forEach(choice => choice.addEventListener('change', showChosen));
  showChosen();

  onSubmit(form, async ({ method, phoneNumber = '', network = '' }) => {
    const started = await checkout.buy(item, method, options, { phoneNumber, network });
    navigate(started.redirect ?? address(PAGES.processing, { purchase: started.id }));
  }, document);
}

/** A-52: a premium lesson is not sold on its own; the page leads to the lesson passes. */
function lessonsOpenWithAPass(view, document, item) {
  say(view, document, `“${item.title}” opens with a lesson pass, which opens every premium lesson, in every class, for a day, a week or a month. `);
  const choose = element(document, 'a', 'font-label text-label-lg text-secondary-blue underline', 'Choose a lesson pass');
  choose.setAttribute('href', LESSON_PASS);
  view.append(choose);
}

/** Where a payment that has ended, or never started, is shown; null while it is pending or once it is refunded. */
function outcomePage(receipt) {
  switch (receipt.status) {
    case 'COMPLETED': return address(PAGES.successful, { purchase: receipt.id });
    case 'FAILED': return address(PAGES.failed, { purchase: receipt.id });
    case 'CANCELLED': return address(PAGES.cancelled, { kind: receipt.kind, id: receipt.resourceId });
    case 'INITIATED': return address(PAGES.confirmation, { kind: receipt.kind, id: receipt.resourceId });
    default: return null;
  }
}

/**
 * Payment Processing (SRS 12.2, 12.3): a pending payment, with its reference. In test mode the student says here how
 * the test provider answers (A-38); with a real provider they ask again (SRS 12.2 step 14). A payment that has ended
 * goes to its outcome's page.
 */
export async function bindPaymentProcessing(view, { checkout, purchase, document, navigate, every = (tick, ms) => setInterval(tick, ms) }) {
  const receipt = purchase ? await found(() => checkout.receipt(purchase)) : null;
  if (!receipt) return say(view, document, notAvailable('payment'));
  const ended = outcomePage(receipt);
  if (ended) return navigate(ended);
  if (receipt.status === 'REFUNDED') return say(view, document, `This payment for “${receipt.title}” was refunded.`);

  const { testMode, live } = await checkout.options();
  const slot = slots(view, document, 'payment');
  write(slot('status'), 'Status: Pending Verification');
  write(slot('item'), `${receipt.title} • ${receipt.amount}`);
  write(slot('reference'), `Transaction Reference: ${receipt.reference}`);
  view.querySelector('[data-part=simulate]').hidden = !testMode;
  view.querySelector('[data-part=check]').hidden = testMode;

  const buttons = [...view.querySelectorAll('[data-outcome]'), ...view.querySelectorAll('[data-action=check]')];
  const answer = ask => async () => {
    buttons.forEach(button => { button.disabled = true; });
    try {
      const now = await ask();
      const next = outcomePage(now);
      if (next) return navigate(next);
      showMessage(view, 'The provider has not confirmed this payment yet. Please check again in a minute.', document, 'success');
    } catch (error) {
      showMessage(view, error.message, document);
    } finally {
      buttons.forEach(button => { button.disabled = false; });
    }
  };
  for (const button of view.querySelectorAll('[data-outcome]')) {
    button.addEventListener('click', answer(() => checkout.simulate(receipt, button.dataset.outcome)));
  }
  view.querySelector('[data-action=check]')?.addEventListener('click', answer(() => checkout.check(receipt.id)));

  if (live) { // A-43, A-44: the provider confirms the payment; this page asks it every few seconds
    write(slot('instructions'), receipt.paidWith === 'CARD'
      ? 'We are confirming your card payment with the provider. This page updates by itself.'
      : 'Check your phone and enter your Mobile Money PIN to approve the payment. This page updates by itself.');
    let asked = 0;
    let timer = null;
    const tick = async () => {
      if (++asked > 40) return clearInterval(timer); // about 3 minutes; after that the student can still check by hand
      try {
        const next = outcomePage(await checkout.check(receipt.id));
        if (next) {
          clearInterval(timer);
          navigate(next);
        }
      } catch { /* a failed check is tried again on the next tick */ }
    };
    timer = every(tick, 5000);
  }
}

/** Where a payment is shown while it is pending or once it has ended; null once it is refunded. */
const pageOf = receipt => (receipt.status === 'PENDING' ? address(PAGES.processing, { purchase: receipt.id }) : outcomePage(receipt));

/** Loads the purchase of a page about one payment; a missing one says so, and one with another status goes to its page. */
async function paymentFor(view, { checkout, purchase, document, navigate }, status) {
  const receipt = purchase ? await found(() => checkout.receipt(purchase)) : null;
  if (!receipt) {
    say(view, document, notAvailable('payment'));
    return null;
  }
  if (receipt.status === status) return receipt;
  const page = pageOf(receipt);
  if (page) navigate(page);
  else say(view, document, `This payment for “${receipt.title}” was refunded.`);
  return null;
}

/** Payment Successful (FR-046, FR-067, SRS 12.1): what was bought, the amount and the reference, and the way to it. */
export async function bindPaymentSuccessful(view, context) {
  const receipt = await paymentFor(view, context, 'COMPLETED');
  if (!receipt) return;
  const slot = slots(view, context.document, 'receipt');
  write(slot('noun'), `${receipt.noun}:`);
  write(slot('title'), receipt.title);
  write(slot('amount'), receipt.amount);
  write(slot('reference'), receipt.reference);
  write(slot('open'), receipt.kind === PASSES ? 'Browse Lessons' : `Open ${receipt.noun}`);
  link(slot('open'), detailsOf(receipt.kind, receipt.resourceId));
}

/**
 * Payment Failed (SRS 12.2, FR-069): nothing was granted, the reference to report if money left the student's
 * account (FR-071), and a retry, which checks the earlier attempts first (A-25).
 */
export async function bindPaymentFailed(view, context) {
  const receipt = await paymentFor(view, context, 'FAILED');
  if (!receipt) return;
  const slot = slots(view, context.document, 'receipt');
  write(slot('explanation'), `Your payment for “${receipt.title}” was not confirmed, so you do not have access to it yet. `
    + 'If money left your account, report it under Help and Support with the reference below.');
  write(slot('reference'), receipt.reference ? `Reference: ${receipt.reference}` : '');
  link(slot('retry'), address(PAGES.confirmation, { kind: receipt.kind, id: receipt.resourceId }));
}

/** Payment Cancelled (SRS 12.3): nothing was granted; the page leads back to the item, or to the premium guides. */
export function bindPaymentCancelled(view, { kind, id, document }) {
  const back = slots(view, document, 'cancelled')('back');
  const item = id && detailsOf(kind, id);
  write(back, kind === PASSES ? 'Browse Lessons' : item ? `Return to ${NOUNS[kind]} Details` : 'Browse Premium Guides');
  link(back, item || '/content/pages/premium-guides-catalogue/PremiumGuidesCatalogue.html');
}

/** One purchase in the history: a pending one leads to where it is followed. */
function historyRow(document, receipt) {
  const row = element(document, 'tr');
  const page = detailsOf(receipt.kind, receipt.resourceId);
  let status = statusPill(document, receipt);
  if (receipt.status === 'PENDING') {
    const follow = linkTo(document, address(PAGES.processing, { purchase: receipt.id }), undefined, '');
    follow.append(status);
    status = follow;
  }
  row.append(
    cell(document, receipt.started, 'p-gutter-md font-body text-body-md text-text-muted whitespace-nowrap'),
    cell(document, page ? linkTo(document, page, receipt.title) : receipt.title),
    cell(document, receipt.amount, 'p-gutter-md font-body text-body-md text-on-surface tabular-nums whitespace-nowrap'),
    cell(document, receipt.reference || '—', 'p-gutter-md font-mono text-mono-sm text-text-muted break-all'),
    cell(document, status));
  return row;
}

/** Purchase History (FR-050, FR-068): the student's purchases, newest first. */
export async function bindPurchaseHistory(list, { checkout, document }) {
  const history = await checkout.history();
  list.replaceChildren(...(history.length
    ? history.map(receipt => historyRow(document, receipt))
    : [emptyRow(document, 5, 'You have not bought anything yet.')]));
}
