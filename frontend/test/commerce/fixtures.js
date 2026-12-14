// What the payment endpoints answer, as the commerce tests use it: a guide for sale and a purchase of it.

export const levels = [{ id: 'l-4', code: 'S4', name: 'Senior Four' }];
export const subjects = [{ id: 's-1', name: 'Mathematics' }];

export const guide = (changes = {}) => ({
  type: 'PREMIUM_GUIDE', id: 'g-1', title: 'Worked answers', educationLevelId: 'l-4', subjectId: 's-1',
  accessLevel: 'PREMIUM', price: { amount: 15000, currency: 'UGX' }, status: 'PUBLISHED', ...changes,
});

export const purchase = (changes = {}) => ({
  id: 'p-1', type: 'PREMIUM_GUIDE', resourceId: 'g-1', title: 'Worked answers', price: { amount: 15000, currency: 'UGX' },
  method: 'MOBILE_MONEY', status: 'INITIATED', transactionReference: null, initiatedAt: '2026-12-14T08:00:00Z',
  updatedAt: '2026-12-14T08:00:00Z', completedAt: null, buyer: null, ...changes,
});

/** A receipt as the checkout use cases give it. */
export const receipt = (changes = {}) => ({
  id: 'p-1', kind: 'premium-guides', resourceId: 'g-1', noun: 'Guide', title: 'Worked answers', amount: 'UGX 15,000',
  method: 'Mobile Money', reference: 'TEST-1', status: 'PENDING', statusLabel: 'Pending', started: '14 Dec 2026',
  completed: '', ...changes,
});
