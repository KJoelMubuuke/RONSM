// Use cases: the administrator's side of payments (SRS 4.3, 14.1): every transaction with its student (FR-068),
// one transaction, refunds and corrections (FR-072), what was bought (FR-070), and guide prices (FR-049).
import { receiptOf } from './checkout.js';

/** The student who paid: name and contact, or the contact alone; an erased account has neither (SRS 16.3). */
function studentOf(buyer) {
  if (!buyer?.contact) return 'A deleted account';
  return buyer.displayName ? `${buyer.displayName} (${buyer.contact})` : buyer.contact;
}

export const transactionOf = purchase => ({ ...receiptOf(purchase), student: studentOf(purchase.buyer) });

/** @param api commerce/infrastructure/commerce-api.js, or a fake in tests */
export function createTransactions({ api }) {
  return {
    /** FR-068: newest first. */
    async all() {
      return (await api.transactions()).map(transactionOf);
    },
  };
}
