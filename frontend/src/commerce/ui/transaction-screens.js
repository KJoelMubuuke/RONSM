// Binds the administrator's payment screens (SRS 14.1) to their use cases: transactions, one transaction, purchases
// and prices. Everything from the API is written as text.
import { address, element, found, notAvailable, say, slots, write } from '../../shared/ui/elements.js';
import { showMessage } from '../../shared/ui/forms.js';
import { STATUSES } from '../application/checkout.js';
import { cell, emptyRow, linkTo, statusPill } from './commerce-elements.js';

export const TRANSACTION_DETAILS = '/commerce/pages/admin-transaction-details/TransactionDetails.html';
/** Where a guide's price is changed (content's Edit Premium Guide, FR-049). */
const EDIT_GUIDE = '/content/pages/admin-edit-guide/EditPremiumGuide.html';

function transactionRow(document, transaction) {
  const row = element(document, 'tr');
  row.append(
    cell(document, transaction.reference || '—', 'p-gutter-md font-mono text-mono-sm text-on-surface break-all'),
    cell(document, transaction.student),
    cell(document, transaction.amount, 'p-gutter-md font-body text-body-md text-on-surface tabular-nums whitespace-nowrap'),
    cell(document, statusPill(document, transaction)),
    cell(document, linkTo(document, address(TRANSACTION_DETAILS, { id: transaction.id }), 'View')));
  return row;
}

/** Transaction Management (FR-068, SRS 12.3, 14.1): every transaction, newest first, filtered by status. */
export async function bindTransactionManagement(view, { transactions, document }) {
  const all = await transactions.all();
  const filter = view.querySelector('[data-filter=status]');
  const list = view.querySelector('[data-list=transactions]');
  const counted = status => all.filter(transaction => transaction.status === status).length;
  const option = (value, text) => Object.assign(element(document, 'option', undefined, text), { value });
  filter.replaceChildren(option('', `All Statuses (${all.length})`),
    ...Object.entries(STATUSES).map(([status, label]) => option(status, `${label} (${counted(status)})`)));

  const show = () => {
    const shown = all.filter(transaction => !filter.value || transaction.status === filter.value);
    const none = all.length ? 'No transaction has this status.' : 'No payment has been made yet.';
    list.replaceChildren(...(shown.length ? shown.map(transaction => transactionRow(document, transaction)) : [emptyRow(document, 5, none)]));
  };
  filter.addEventListener('change', show);
  show();
}

/** One purchase: who bought what, for how much, and whether the access it paid for is still active. */
function purchaseRow(document, purchase) {
  const row = element(document, 'tr');
  const access = element(document, 'span', `inline-block px-2 py-0.5 rounded-full font-label text-label-sm whitespace-nowrap ${purchase.active
    ? 'bg-primary-green text-on-primary-green' : 'bg-surface-neutral-tint text-on-surface-neutral-tint'}`, purchase.access);
  row.append(
    cell(document, purchase.student),
    cell(document, linkTo(document, address(TRANSACTION_DETAILS, { id: purchase.id }), purchase.title)),
    cell(document, purchase.amount, 'p-gutter-md font-body text-body-md text-on-surface tabular-nums whitespace-nowrap'),
    cell(document, access));
  return row;
}

/** Purchases Management (FR-046, FR-070, SRS 14.1): what was bought, newest first, and whether its access is active. */
export async function bindPurchasesManagement(list, { transactions, document }) {
  const bought = await transactions.purchases();
  list.replaceChildren(...(bought.length
    ? bought.map(purchase => purchaseRow(document, purchase))
    : [emptyRow(document, 4, 'Nothing has been bought yet.')]));
}

function priceRow(document, guide) {
  const row = element(document, 'tr');
  const status = element(document, 'span', 'inline-block px-2 py-0.5 rounded-full bg-surface-neutral-tint text-on-surface-neutral-tint font-label text-label-sm whitespace-nowrap', guide.statusLabel);
  row.append(
    cell(document, guide.editable ? linkTo(document, address(EDIT_GUIDE, { kind: 'premium-guides', id: guide.id }), guide.title) : guide.title),
    cell(document, guide.place, 'p-gutter-md font-body text-body-md text-text-muted'),
    cell(document, guide.price, 'p-gutter-md font-body text-body-md text-on-surface tabular-nums whitespace-nowrap'),
    cell(document, status));
  return row;
}

/** Pricing Management (FR-049): every premium guide's price; a guide that is not archived leads to where it is changed. */
export async function bindPricingManagement(list, { transactions, document }) {
  const guides = await transactions.pricing();
  list.replaceChildren(...(guides.length
    ? guides.map(guide => priceRow(document, guide))
    : [emptyRow(document, 4, 'No premium guide has been added yet.')]));
}

/**
 * Transaction Details (FR-050, FR-072, SRS 14.1): one transaction. A completed one can have a refund recorded, once the
 * money has been returned through the provider (A-26); a pending one can be checked again with the provider.
 */
export async function bindTransactionDetails(view, { transactions, id, document, confirm }) {
  let transaction = id ? await found(() => transactions.one(id)) : null;
  if (!transaction) return say(view, document, notAvailable('transaction'));
  const slot = slots(view, document, 'transaction');
  const part = name => view.querySelector(`[data-part=${name}]`);

  const show = () => {
    write(slot('crumb'), transaction.reference || 'No reference yet');
    write(slot('heading'), transaction.reference ? `Transaction ${transaction.reference}` : 'Transaction without a reference');
    slot('status')?.replaceChildren(statusPill(document, transaction));
    write(slot('student'), transaction.student);
    write(slot('item'), `${transaction.noun}: ${transaction.title}`);
    write(slot('amount'), transaction.amount);
    write(slot('method'), transaction.method);
    write(slot('started'), transaction.started);
    write(slot('completed'), transaction.completed || '—');
    write(slot('reconciliation'), transaction.reconciliation);
    part('refund').hidden = transaction.status !== 'COMPLETED';
    part('check').hidden = transaction.status !== 'PENDING';
  };
  show();

  const act = (action, message) => async event => {
    const button = event.target;
    button.disabled = true;
    try {
      transaction = await action(transaction);
      show();
      showMessage(view, message(transaction), document, 'success');
    } catch (error) {
      showMessage(view, error.message, document);
    } finally {
      button.disabled = false;
    }
  };
  view.querySelector('[data-action=refund]').addEventListener('click', async event => {
    const question = `Record a refund for “${transaction.title}” (${transaction.reference})? Do this only after the money has been `
      + 'returned through the provider. The student will no longer have access to it.';
    if (!confirm(question)) return;
    await act(current => transactions.refund(current), refunded => `The refund is recorded. The student no longer has access to “${refunded.title}”.`)(event);
  });
  view.querySelector('[data-action=check]').addEventListener('click',
    act(current => transactions.check(current), checked => checked.reconciliation));
}
