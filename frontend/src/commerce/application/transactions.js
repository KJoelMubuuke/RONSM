// Use cases: the administrator's side of payments (SRS 4.3, 14.1): every transaction with its student (FR-068),
// one transaction, refunds and corrections (FR-072), what was bought (FR-070), and guide prices (FR-049).
import { money } from '../../shared/format.js';
import { receiptOf } from './checkout.js';

const PUBLICATION = { DRAFT: 'Draft', SUBMITTED_FOR_REVIEW: 'Submitted for review', APPROVED: 'Approved', PUBLISHED: 'Published', ARCHIVED: 'Archived' };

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
  let curriculum;
  const names = () => (curriculum ??= Promise.all([api.levels(), api.subjects()]).then(([levels, subjects]) => ({
    levels: new Map(levels.map(level => [level.id, level])),
    subjects: new Map(subjects.map(subject => [subject.id, subject])),
  })));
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

    /** FR-049: every premium guide in any status, with its place, current price and status; archived ones are read-only. */
    async pricing() {
      const [guides, { levels, subjects }] = await Promise.all([api.priced(), names()]);
      return guides.map(({ resource }) => ({
        id: resource.id,
        title: resource.title,
        place: [subjects.get(resource.subjectId)?.name, levels.get(resource.educationLevelId)?.code].filter(Boolean).join(' • '),
        price: resource.price ? money(resource.price) : 'No price yet',
        status: resource.status,
        statusLabel: PUBLICATION[resource.status] ?? resource.status,
        editable: resource.status !== 'ARCHIVED',
      }));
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
