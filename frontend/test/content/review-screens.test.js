// The review screens (SRS 6.10, 14.1, 16.1, 16.2, FR-019, FR-038, FR-049): the queue, the review of one item with its
// checklist, and sending a submission back to its creator.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindApprovalDetails, bindRequestChanges, bindReviewQueue } from '../../src/content/ui/review-screens.js';
import { el, fakeDocument } from '../dom.js';
import { apiError } from '../fakes.js';

const APPROVAL = '/content/pages/admin-approval-details/ContentApprovalDetails.html';
const CHANGES = '/content/pages/admin-request-changes/ContentRejection.html';

const item = (changes = {}) => ({
  id: 'g', kind: 'premium-guides', type: 'PREMIUM_GUIDE', typeLabel: 'Premium guide', title: 'Paper 1 worked guide', description: 'Solutions',
  subject: 'Physics', level: 'S4', topic: '', access: 'PREMIUM', price: 'UGX 15,000', updated: '12 Dec 2026',
  status: 'SUBMITTED_FOR_REVIEW', statusLabel: 'Submitted for review', origin: 'Original to the platform', source: 'RONSM examiners',
  rightsConfirmed: false, paper: 'Physics Paper 1 (2024)', needsPrice: false, ...changes,
});
const lesson = (changes = {}) => item({ id: 'l', kind: 'lessons', type: 'LESSON', typeLabel: 'Recorded lesson', title: 'Refraction', access: 'FREE', price: null, paper: null, duration: '25 min', ...changes });

function fakeReview(answers = {}) {
  const asked = [];
  const answer = async (name, ...args) => {
    asked.push([name, ...args]);
    const value = answers[name];
    if (value instanceof Error) throw value;
    return typeof value === 'function' ? value(...args) : value;
  };
  return {
    asked,
    review: {
      queue: () => answer('queue'),
      item: (kind, id) => answer('item', kind, id),
      approveAndPublish: (chosen, fields) => answer('approveAndPublish', chosen, fields),
      requestChanges: (kind, id) => answer('requestChanges', kind, id),
    },
  };
}

// ---- The queue ----

function queueScreen(review) {
  const waiting = el('tbody', { 'data-list': 'review' });
  const approved = el('tbody', { 'data-list': 'approved' });
  const document = fakeDocument(el('table', {}, waiting), el('table', {}, approved));
  return { waiting, approved, ready: bindReviewQueue({ waiting, approved }, { review, document }) };
}

test('SRS 14.1: each submission links to its review, with its kind, class and subject, access, and when it last changed', async () => {
  const { waiting, approved, ready } = queueScreen(fakeReview({ queue: { waiting: [item()], approved: [lesson({ status: 'APPROVED' })] } }).review);
  await ready;

  const [row] = waiting.querySelectorAll('tr');
  const links = row.querySelectorAll('a').map(a => a.getAttribute('href'));
  assert.deepEqual(links, [`${APPROVAL}?kind=premium-guides&id=g`, `${APPROVAL}?kind=premium-guides&id=g`]);
  for (const part of ['Paper 1 worked guide', 'Premium guide', 'S4 Physics', 'PREMIUM', 'UGX 15,000', '12 Dec 2026', 'Review']) {
    assert.ok(row.text.includes(part), `${part} in ${row.text}`);
  }
  assert.equal(approved.querySelectorAll('tr').length, 1);
  assert.ok(approved.text.includes('Refraction'));
});

test('empty lists say so', async () => {
  const { waiting, approved, ready } = queueScreen(fakeReview({ queue: { waiting: [], approved: [] } }).review);
  await ready;

  assert.equal(waiting.text, 'Nothing is waiting for review.');
  assert.equal(approved.text, 'Nothing is waiting to be published.');
});

test('a refusal, as for a content creator, is shown in the list', async () => {
  const { waiting, ready } = queueScreen(fakeReview({ queue: apiError(403, 'Only administrators review content') }).review);
  await ready;

  assert.equal(waiting.text, 'Only administrators review content');
});

// ---- The review of one item ----

function approvalScreen(review, kind = 'premium-guides', id = 'g') {
  const slot = name => el('span', { 'data-review': name });
  const check = name => el('input', { type: 'checkbox', name, required: '' });
  const form = el('form', { 'data-form': 'approve' },
    el('div', { 'data-part': 'guide-checks' }, check('answers'), check('working')),
    el('div', { 'data-part': 'paper-check' }, check('paper')),
    check('rights'),
    el('div', { 'data-part': 'price', hidden: '' }, el('input', { name: 'price' })),
    el('button', { type: 'submit' }));
  const view = el('div', {}, ...['title', 'type', 'status', 'meta', 'topic', 'facts', 'description', 'access', 'price', 'origin', 'source', 'rights', 'paper'].map(slot),
    el('div', { 'data-part': 'publish', hidden: '' }, form), el('a', { 'data-part': 'changes', hidden: '' }));
  const document = fakeDocument(el('nav', {}, slot('crumb')), view);
  const ready = bindApprovalDetails(view, { review, kind, id, document });
  return {
    view, form, ready,
    shown: name => document.querySelector(`[data-review=${name}]`),
    part: name => view.querySelector(`[data-part=${name}]`),
    input: name => form.querySelector(`[name=${name}]`),
    alert: () => form.querySelector('[role=alert]'),
  };
}

test('SRS 6.10, 16.1: the review page shows the item, its status, origin, attribution, rights and the paper it solves', async () => {
  const { review, asked } = fakeReview({ item: item() });
  const { ready, shown } = approvalScreen(review);
  await ready;

  assert.deepEqual(asked, [['item', 'premium-guides', 'g']]);
  assert.equal(shown('crumb').text, 'Paper 1 worked guide');
  assert.equal(shown('title').text, 'Paper 1 worked guide');
  assert.equal(shown('type').text, 'Premium guide');
  assert.equal(shown('status').text, 'Submitted for review');
  assert.equal(shown('meta').text, 'Physics • S4');
  assert.equal(shown('origin').text, 'Original to the platform');
  assert.equal(shown('source').text, 'RONSM examiners');
  assert.equal(shown('rights').text, 'Not confirmed yet');
  assert.equal(shown('paper').text, 'Physics Paper 1 (2024)');
  assert.equal(shown('price').text, 'UGX 15,000');
});

test('SRS 16.2: a guide is checked for its answers, working and paper; other kinds only for their rights (FR-038)', async () => {
  const guide = approvalScreen(fakeReview({ item: item() }).review);
  await guide.ready;
  assert.equal(guide.part('guide-checks').hidden, false);
  assert.equal(guide.part('paper-check').hidden, false);
  assert.equal(guide.input('answers').disabled, false);

  const unlinked = approvalScreen(fakeReview({ item: item({ paper: null }) }).review);
  await unlinked.ready;
  assert.equal(unlinked.part('paper-check').hidden, true);
  assert.equal(unlinked.input('paper').disabled, true);

  const other = approvalScreen(fakeReview({ item: lesson() }).review, 'lessons', 'l');
  await other.ready;
  assert.equal(other.part('guide-checks').hidden, true);
  assert.equal(other.input('answers').disabled, true);
  assert.equal(other.input('rights').disabled, false);
  assert.equal(other.shown('facts').text, '25 min');
});

test('FR-049: the price is asked for only when a premium item has none', async () => {
  const unpriced = approvalScreen(fakeReview({ item: item({ needsPrice: true, price: null }) }).review);
  await unpriced.ready;
  assert.equal(unpriced.part('price').hidden, false);
  assert.equal(unpriced.input('price').disabled, false);

  const priced = approvalScreen(fakeReview({ item: item() }).review);
  await priced.ready;
  assert.equal(priced.part('price').hidden, true);
  assert.equal(priced.input('price').disabled, true);
});

test('FR-019: a submission is approved and published or sent back; an approved item is only published; others neither', async () => {
  const cases = [
    ['SUBMITTED_FOR_REVIEW', false, 'Approve & Publish', false],
    ['APPROVED', false, 'Publish', true],
    ['PUBLISHED', true, null, true],
    ['DRAFT', true, null, true],
  ];
  for (const [status, publishHidden, button, changesHidden] of cases) {
    const { ready, part, form } = approvalScreen(fakeReview({ item: item({ status }) }).review);
    await ready;

    assert.equal(part('publish').hidden, publishHidden, status);
    if (button) assert.equal(form.querySelector('[type=submit]').text, button, status);
    assert.equal(part('changes').hidden, changesHidden, status);
  }
  const { ready, part } = approvalScreen(fakeReview({ item: item() }).review);
  await ready;
  assert.equal(part('changes').getAttribute('href'), `${CHANGES}?kind=premium-guides&id=g`);
});

test('sending the form approves and publishes the item, then shows its new status', async () => {
  let status = 'SUBMITTED_FOR_REVIEW';
  const { review, asked } = fakeReview({
    item: () => item({ status, statusLabel: status === 'PUBLISHED' ? 'Published' : 'Submitted for review' }),
    approveAndPublish: async () => { status = 'PUBLISHED'; },
  });
  const { ready, form, shown, part, alert, input } = approvalScreen(review);
  await ready;
  input('price').value = '';

  await form.fire('submit');

  assert.equal(asked[1][0], 'approveAndPublish');
  assert.equal(asked[1][1].id, 'g');
  assert.equal(asked[1][2].price, '');
  assert.equal(shown('status').text, 'Published');
  assert.equal(part('publish').hidden, false, 'the form stays visible to show its message');
  assert.equal(form.querySelector('[type=submit]').hidden, true);
  assert.equal(alert().text, '“Paper 1 worked guide” is published.');
});

test('a refusal is shown in the form', async () => {
  const { ready, form, alert } = approvalScreen(fakeReview({ item: item(), approveAndPublish: new Error('“Paper 1 worked guide” was approved, but not published: no file') }).review);
  await ready;

  await form.fire('submit');

  assert.equal(alert().text, '“Paper 1 worked guide” was approved, but not published: no file');
});

test('an unknown item is not available', async () => {
  const { ready, view } = approvalScreen(fakeReview({ item: apiError(404, 'No resource') }).review);
  await ready;

  assert.ok(view.text.startsWith('This item is not available'), view.text);
});

// ---- Requesting changes ----

function changesScreen(review) {
  const form = el('form', { 'data-form': 'request-changes' }, el('button', { type: 'submit' }));
  const view = el('div', {}, el('strong', { 'data-review': 'title' }), el('span', { 'data-review': 'status' }), el('p', { 'data-review': 'note', hidden: '' }), form);
  const document = fakeDocument(view);
  const ready = bindRequestChanges(view, { review, kind: 'lessons', id: 'l', document });
  return { view, form, ready, shown: name => view.querySelector(`[data-review=${name}]`), alert: () => form.querySelector('[role=alert]') };
}

test('FR-019: a submission is sent back to its creator as a draft', async () => {
  const { review, asked } = fakeReview({ item: lesson() });
  const { ready, form, shown, alert } = changesScreen(review);
  await ready;
  assert.equal(shown('title').text, 'Refraction');
  assert.equal(shown('status').text, 'Submitted for review');

  await form.fire('submit');

  assert.deepEqual(asked.at(-1), ['requestChanges', 'lessons', 'l']);
  assert.equal(alert().text, '“Refraction” went back to its creator as a draft.');
  assert.equal(form.querySelector('[type=submit]').hidden, true);
});

test('only a submission waiting for review can be sent back', async () => {
  const { ready, form, shown } = changesScreen(fakeReview({ item: lesson({ status: 'PUBLISHED', statusLabel: 'Published' }) }).review);
  await ready;

  assert.equal(form.hidden, true);
  assert.equal(shown('note').hidden, false);
  assert.equal(shown('note').text, 'Only a submission waiting for review can be sent back. This one is published.');
});
