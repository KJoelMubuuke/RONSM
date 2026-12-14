import { test } from 'node:test';
import assert from 'node:assert/strict';
import { CATEGORIES, createSupport } from '../../src/support/application/support.js';
import { InputError } from '../../src/shared/errors.js';
import { fakeApi } from '../fakes.js';

const request = (changes = {}) => ({
  id: '6f1c2a10-0000-4000-8000-000000000001', requesterId: 'u-1', category: 'PAYMENT_PROBLEM', message: 'Still locked',
  resource: null, status: 'OPEN', submittedAt: '2026-12-14T08:00:00Z', resolution: null, resolvedAt: null, ...changes,
});

test('FR-071: a request is sent with its category and message, trimmed; an empty message is not sent', async () => {
  const { api, calls } = fakeApi();
  const support = createSupport({ api });

  await support.submit({ category: 'GENERAL', message: '  How do I change my class?  ' });
  await assert.rejects(support.submit({ category: 'GENERAL', message: '   ' }), InputError);

  assert.deepEqual(calls, [['submit', { category: 'GENERAL', message: 'How do I change my class?' }]]);
  assert.deepEqual(CATEGORIES.map(category => category.value), ['PAYMENT_PROBLEM', 'GUIDE_ERROR', 'GENERAL', 'FEEDBACK']);
});

test('FR-071: the student\'s requests show a short reference, the category and status in words, the day and the answer', async () => {
  const { api } = fakeApi({ mine: [request({ status: 'RESOLVED', resolution: 'Unlocked now.' })] });

  const [mine] = await createSupport({ api }).mine();

  assert.deepEqual([mine.ref, mine.categoryName, mine.statusName, mine.submitted, mine.resolution],
    ['#6F1C2A10', 'Payment problem', 'Resolved', '14 Dec 2026', 'Unlocked now.']);
});

test('FR-072, SRS 14.1: the support queue holds payment and general requests, feedback holds feedback and guide errors, each with who sent it', async () => {
  const { api, calls } = fakeApi({
    open: [request(), request({ id: 'b', category: 'FEEDBACK' }), request({ id: 'c', category: 'GUIDE_ERROR', requesterId: 'u-1' }), request({ id: 'd', category: 'GENERAL', requesterId: 'u-2' })],
    user: id => ({ userId: id, contact: `${id}@example.com`, displayName: id === 'u-1' ? 'Amina' : null }),
  });
  const support = createSupport({ api });

  const queue = await support.queue('support');
  const feedback = await support.queue('feedback');

  assert.deepEqual(queue.map(item => [item.categoryName, item.from]), [['Payment problem', 'Amina'], ['General question', 'u-2@example.com']]);
  assert.deepEqual(feedback.map(item => item.categoryName), ['Feedback', 'Guide error']);
  assert.equal(calls.filter(([method]) => method === 'user').length, 2, 'each sender is read once');
});

test('FR-072: resolving needs a note, which is sent trimmed', async () => {
  const { api, calls } = fakeApi();
  const support = createSupport({ api });

  await assert.rejects(support.resolve('r-1', ' '), InputError);
  await support.resolve('r-1', ' Refunded. ');

  assert.deepEqual(calls, [['resolve', 'r-1', 'Refunded.']]);
});

test('FR-052: a guide error is offered only from a guide, and the report names that guide', async () => {
  const { api, calls } = fakeApi();
  const support = createSupport({ api });

  assert.deepEqual(support.categoriesFor(null).map(category => category.value), ['PAYMENT_PROBLEM', 'GENERAL', 'FEEDBACK']);
  assert.deepEqual(support.categoriesFor('gui-1').map(category => category.value), ['GUIDE_ERROR', 'PAYMENT_PROBLEM', 'GENERAL', 'FEEDBACK']);
  await support.submit({ category: 'GUIDE_ERROR', message: 'Question 4b is wrong', guideId: 'gui-1' });

  assert.deepEqual(calls, [['submit', { category: 'GUIDE_ERROR', message: 'Question 4b is wrong', resourceKind: 'premium-guides', resourceId: 'gui-1' }]]);
});
