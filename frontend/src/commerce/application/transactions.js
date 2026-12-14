// Use cases: the administrator's side of payments (SRS 4.3, 14.1): every transaction with its student (FR-068),
// one transaction, refunds and corrections (FR-072), what was bought (FR-070), and guide prices (FR-049).
import { receiptOf } from './checkout.js';

/** The student who paid: name and contact, or the contact alone; an erased account has neither (SRS 16.3). */
function studentOf(buyer) {
  if (!buyer?.contact) return 'A deleted account';
  return buyer.displayName ? `${buyer.displayName} (${buyer.contact})` : buyer.contact;
}

/** What the platform knows of a payment (SRS 7.3: confirmations are verified on the server, never trusted from a client). */
const RECONCILIATIONS = {
  INITIATED: 'Not paid yet: the provider has given no reference.',
  PENDING: 'Waiting for the provider to confirm the payment.',
  COMPLETED: 'Verified by the server with the provider; access was granted.',
  FAILED: 'Not confirmed by the provider, or paid a different amount: nothing was granted.',
  CANCELLED: 'Cancelled before payment: nothing was granted.',
  REFUNDED: 'Refunded: the access it paid for was removed.',
};

export const transactionOf = purchase => ({
  ...receiptOf(purchase), student: studentOf(purchase.buyer), reconciliation: RECONCILIATIONS[purchase.status] ?? '',
});

/** @param api commerce/infrastructure/commerce-api.js, or a fake in tests */
export function createTransactions({ api }) {
  const one = async id => transactionOf(await api.transaction(id));
  return {
    /** FR-068: newest first. */
    async all() {
      return (await api.transactions()).map(transactionOf);
    },

    /** FR-046, FR-070, FR-072: what was bought (completed payments), with whether its access is still active. */
    async purchases() {
      return (await api.transactions())
        .filter(purchase => purchase.status === 'COMPLETED' || purchase.status === 'REFUNDED')
        .map(purchase => {
          const active = purchase.status === 'COMPLETED';
          return { ...transactionOf(purchase), active, access: active ? 'Active' : 'Removed (refunded)' };
        });
    },

    /** FR-050: one transaction, with its student. */
    one,

    /** FR-072, A-26: records a refund already made with the provider; the access it paid for is removed. */
    async refund({ id }) {
      await api.refund(id);
      return one(id);
    },

    /** FR-072, SRS 12.2 step 14: asks the provider again about a pending payment. */
    async check({ id }) {
      await api.check(id);
      return one(id);
    },
  };
}
