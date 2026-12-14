// Binds the administrator's payment screens (SRS 14.1) to their use cases: transactions, one transaction, purchases
// and prices. Everything from the API is written as text.
import { address, element } from '../../shared/ui/elements.js';
import { STATUSES } from '../application/checkout.js';
import { cell, emptyRow, linkTo, statusPill } from './commerce-elements.js';

export const TRANSACTION_DETAILS = '/commerce/pages/admin-transaction-details/TransactionDetails.html';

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
