// Use cases: asking for help and giving feedback (FR-052, FR-071), and the administrators' queues where requests are
// answered (FR-072, SRS 14.1). The support queue holds payment problems and general questions; the feedback queue
// holds feedback and guide error reports, as the designs split them.
import { InputError } from '../../shared/errors.js';
import { day } from '../../shared/format.js';

export const CATEGORIES = Object.freeze([
  { value: 'PAYMENT_PROBLEM', name: 'Payment problem' },
  { value: 'GUIDE_ERROR', name: 'Guide error' },
  { value: 'GENERAL', name: 'General question' },
  { value: 'FEEDBACK', name: 'Feedback' },
]);
const others = CATEGORIES.filter(category => category.value !== 'GUIDE_ERROR');
const QUEUES = { support: ['PAYMENT_PROBLEM', 'GENERAL'], feedback: ['FEEDBACK', 'GUIDE_ERROR'] };
const STATUSES = { OPEN: 'Open', RESOLVED: 'Resolved' };

/** A request as the screens show it. */
const described = request => ({
  ...request,
  ref: `#${request.id.slice(0, 8).toUpperCase()}`,
  categoryName: CATEGORIES.find(category => category.value === request.category)?.name ?? request.category,
  statusName: STATUSES[request.status] ?? request.status,
  submitted: day(request.submittedAt),
});

const filled = (text, what) => {
  const trimmed = (text ?? '').trim();
  if (!trimmed) throw new InputError(`Please write ${what}.`);
  return trimmed;
};

export function createSupport({ api }) {
  const senders = new Map();
  const senderOf = id => {
    if (!senders.has(id)) senders.set(id, api.user(id).then(user => user.displayName || user.contact).catch(() => 'Unknown user'));
    return senders.get(id);
  };

  return {
    /** FR-052: a guide error must name its guide, so it is offered only when the form was opened from one. */
    categoriesFor: guideId => (guideId ? [...CATEGORIES.filter(category => category.value === 'GUIDE_ERROR'), ...others]
      : others),
    async submit({ category, message, guideId }) {
      const request = { category, message: filled(message, 'your message') };
      return api.submit(guideId ? { ...request, resourceKind: 'premium-guides', resourceId: guideId } : request);
    },
    mine: async () => (await api.mine()).map(described),
    /** @param kind support or feedback. Each sender is read once and named by name, or contact. */
    async queue(kind) {
      const wanted = (await api.open()).filter(request => QUEUES[kind].includes(request.category));
      return Promise.all(wanted.map(async request => ({ ...described(request), from: await senderOf(request.requesterId) })));
    },
    resolve: async (id, note) => api.resolve(id, filled(note, 'what was done')),
  };
}
