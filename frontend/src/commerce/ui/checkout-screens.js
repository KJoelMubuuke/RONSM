// Binds the student's payment screens (SRS 12) to the checkout use cases: confirming a purchase, following the
// payment, its outcome, and the purchase history. Everything from the API is written as text.
import { onSubmit } from '../../shared/ui/forms.js';
import { address, element, found, link, notAvailable, say, slots, write } from '../../shared/ui/elements.js';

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
export const detailsOf = (kind, id) => (DETAILS[kind] ? address(DETAILS[kind], { id }) : null);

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
  if (!item.premium) return say(view, document, `“${item.title}” is free, so there is nothing to buy.`);
  const [options, earlier] = await Promise.all([checkout.options(), checkout.earlier(kind, id)]);

  const slot = slots(view, document, 'checkout');
  write(slot('title'), item.title);
  write(slot('place'), item.place);
  write(slot('price'), item.price);
  write(slot('proceed'), `Proceed to Payment • ${item.price}`);
  link(slot('cancel'), address(PAGES.cancelled, { kind, id }));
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

  onSubmit(view.querySelector('form[data-form=checkout]'), async ({ method }) => {
    const purchase = await checkout.buy(item, method, { testMode: options.testMode });
    navigate(address(PAGES.processing, { purchase: purchase.id }));
  }, document);
}
