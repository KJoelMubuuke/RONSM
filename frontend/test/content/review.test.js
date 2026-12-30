// Use cases: reviewing and publishing content (SRS 6.10, 14.1, 16.1, 16.2, FR-019, FR-038, FR-049). Administrators
// see what waits for review and what is approved but not yet published; they approve, confirm the distribution
// rights and publish, or send a submission back to its creator as a draft.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createReview } from '../../src/content/application/review.js';
import { createCatalogue } from '../../src/content/application/catalogue.js';
import { apiError, fakeApi } from '../fakes.js';

const levels = [{ id: 'l-4', code: 'S4', name: 'Senior 4' }];
const subjects = [{ id: 's-2', name: 'Physics' }];
const resource = (type, id, changes = {}) => ({
  type, id, title: `Item ${id}`, description: 'About it', status: 'SUBMITTED_FOR_REVIEW', educationLevelId: 'l-4', subjectId: 's-2',
  topicId: null, accessLevel: 'FREE', price: null, source: 'UNEB', updatedAt: '2026-12-12T09:30:00Z', ...changes,
});

function review(answers = {}) {
  const { api, calls } = fakeApi({ levels, subjects, topicsOf: () => [], profile: {}, ...answers });
  const asked = () => calls.filter(([name]) => !['levels', 'subjects', 'topicsOf', 'profile'].includes(name));
  return { review: createReview({ api, catalogue: createCatalogue({ api }) }), asked };
}

test('SRS 14.1: the queue holds what waits for review and what is approved but not yet published', async () => {
  const { review: use, asked } = review({
    reviewQueue: [resource('PREMIUM_GUIDE', 'g')],
    managed: [{ resource: resource('LESSON', 'l', { status: 'APPROVED', durationSeconds: 600 }), origin: 'ORIGINAL', rightsConfirmed: false }],
  });

  const { waiting, approved } = await use.queue();

  assert.deepEqual(asked(), [['reviewQueue'], ['managed', { status: 'APPROVED' }]]);
  assert.deepEqual(waiting.map(({ id, kind, typeLabel, level, subject, updated }) => ({ id, kind, typeLabel, level, subject, updated })),
    [{ id: 'g', kind: 'premium-guides', typeLabel: 'Premium guide', level: 'S4', subject: 'Physics', updated: '12 Dec 2026' }]);
  assert.deepEqual(approved.map(({ id, kind, typeLabel, statusLabel }) => ({ id, kind, typeLabel, statusLabel })),
    [{ id: 'l', kind: 'lessons', typeLabel: 'Recorded lesson', statusLabel: 'Approved' }]);
});

test('SRS 16.1: one item shows its status, origin, attribution and whether its rights are confirmed', async () => {
  const { review: use, asked } = review({
    managedOne: { resource: resource('QUESTION_PAPER', 'p', { examinationType: 'PAST_PAPER', year: 2024 }), origin: 'OFFICIAL_EXAMINATION', rightsConfirmed: false },
  });

  const item = await use.item('question-papers', 'p');

  assert.deepEqual(asked(), [['managedOne', 'question-papers', 'p']]);
  assert.equal(item.statusLabel, 'Submitted for review');
  assert.equal(item.origin, 'Official examination');
  assert.equal(item.source, 'UNEB');
  assert.equal(item.rightsConfirmed, false);
  assert.equal(item.examinationType, 'Past paper');
  assert.equal(item.paper, null);
  assert.equal(item.needsPrice, false);
});

test('FR-039, SRS 16.2: a guide shows the paper it solves, and whether it still needs a price', async () => {
  const { review: use, asked } = review({
    managedOne: (kind, id) => (kind === 'premium-guides'
      ? { resource: resource('PREMIUM_GUIDE', id, { accessLevel: 'PREMIUM', questionPaperId: 'p' }), origin: 'ORIGINAL', rightsConfirmed: false }
      : { resource: resource('QUESTION_PAPER', id, { title: 'Physics Paper 1 (2024)' }), origin: 'OFFICIAL_EXAMINATION', rightsConfirmed: true }),
  });

  const item = await use.item('premium-guides', 'g');

  assert.deepEqual(asked(), [['managedOne', 'premium-guides', 'g'], ['managedOne', 'question-papers', 'p']]);
  assert.equal(item.paper, 'Physics Paper 1 (2024)');
  assert.equal(item.needsPrice, true);
});

const submitted = { kind: 'lessons', id: 'l', title: 'Refraction', status: 'SUBMITTED_FOR_REVIEW', rightsConfirmed: false, needsPrice: false };

test('FR-019, FR-038: approving a submission approves it, confirms its rights and publishes it', async () => {
  const { review: use, asked } = review();

  await use.approveAndPublish(submitted, {});

  assert.deepEqual(asked(), [['approve', 'lessons', 'l'], ['confirmRights', 'lessons', 'l'], ['publish', 'lessons', 'l']]);
});

test('an approved item whose rights are confirmed is only published', async () => {
  const { review: use, asked } = review();

  await use.approveAndPublish({ ...submitted, status: 'APPROVED', rightsConfirmed: true }, {});

  assert.deepEqual(asked(), [['publish', 'lessons', 'l']]);
});

test('FR-049: a premium item without a price gets the price given before it is published; without one, nothing is done', async () => {
  const priced = review();
  await priced.review.approveAndPublish({ ...submitted, kind: 'premium-guides', needsPrice: true }, { price: '15000' });
  assert.deepEqual(priced.asked().map(([name, , , body]) => (body ? [name, body] : [name])),
    [['approve'], ['confirmRights'], ['setPrice', { amount: 15000, currency: 'UGX' }], ['publish']]);

  const unpriced = review();
  await assert.rejects(unpriced.review.approveAndPublish({ ...submitted, kind: 'premium-guides', needsPrice: true }, { price: '' }),
    { message: 'Set the price first: a premium resource is published only with a price.' });
  assert.deepEqual(unpriced.asked(), []);
});

test('when a later step fails, the message says how far it went', async () => {
  const { review: use } = review({ publish: apiError(409, 'The file is missing') });

  await assert.rejects(use.approveAndPublish(submitted, {}), { message: '“Refraction” was approved, but not published: The file is missing' });
});

test('FR-019: changes are requested by sending the submission back to its creator', async () => {
  const { review: use, asked } = review();

  await use.requestChanges('lessons', 'l');

  assert.deepEqual(asked(), [['requestChanges', 'lessons', 'l']]);
});

// ---- Published and archived content (SRS 4.3, 6.10, FR-047, FR-057) ----

const managed = (type, id, changes) => ({ resource: resource(type, id, changes), origin: 'ORIGINAL', rightsConfirmed: true });

test('SRS 6.10: the published list holds every published item, with the day it was published and whether it is featured', async () => {
  const { review: use, asked } = review({
    managed: [
      managed('LESSON', 'l', { status: 'PUBLISHED', publishedAt: '2026-12-10T08:00:00Z', featured: true, durationSeconds: 600 }),
      managed('QUESTION_PAPER', 'p', { status: 'PUBLISHED', publishedAt: '2026-12-09T08:00:00Z', featured: false }),
    ],
  });

  const items = await use.published();

  assert.deepEqual(asked(), [['managed', { status: 'PUBLISHED' }]]);
  assert.deepEqual(items.map(({ id, kind, typeLabel, statusLabel, published, featured }) => ({ id, kind, typeLabel, statusLabel, published, featured })), [
    { id: 'l', kind: 'lessons', typeLabel: 'Recorded lesson', statusLabel: 'Published', published: '10 Dec 2026', featured: true },
    { id: 'p', kind: 'question-papers', typeLabel: 'Question paper', statusLabel: 'Published', published: '09 Dec 2026', featured: false },
  ]);
});

test('SRS 4.3: the archived list holds every archived item, with the day it was archived', async () => {
  // an archived item is read-only, so it last changed when it was archived
  const { review: use, asked } = review({
    managed: [managed('ACADEMIC_MATERIAL', 'm', { status: 'ARCHIVED', publishedAt: '2026-11-02T08:00:00Z', updatedAt: '2026-12-11T15:00:00Z' })],
  });

  const [item] = await use.archived();

  assert.deepEqual(asked(), [['managed', { status: 'ARCHIVED' }]]);
  assert.deepEqual({ kind: item.kind, statusLabel: item.statusLabel, archived: item.archived, level: item.level, subject: item.subject },
    { kind: 'materials', statusLabel: 'Archived', archived: '11 Dec 2026', level: 'S4', subject: 'Physics' });
});

test('FR-057: an item is featured on the home screen, or no longer', async () => {
  const { review: use, asked } = review();

  await use.setFeatured({ kind: 'lessons', id: 'l' }, true);
  await use.setFeatured({ kind: 'premium-guides', id: 'g' }, false);

  assert.deepEqual(asked(), [['setFeatured', 'lessons', 'l', true], ['setFeatured', 'premium-guides', 'g', false]]);
});

test('SRS 4.3, FR-047: an item is archived', async () => {
  const { review: use, asked } = review();

  await use.archive({ kind: 'question-papers', id: 'p' });

  assert.deepEqual(asked(), [['archive', 'question-papers', 'p']]);
});

// ---- Management lists (SRS 4.2, 6.10, 14.1) ----

test('SRS 6.10, 14.1: an administrator sees every item of one kind, in any status', async () => {
  const { review: use, asked } = review({ managed: [managed('LESSON', 'l', { status: 'DRAFT' }), managed('LESSON', 'k', { status: 'PUBLISHED' })] });

  const items = await use.manage('LESSON');

  assert.deepEqual(asked(), [['managed', { type: 'LESSON' }]]);
  assert.deepEqual(items.map(({ id, kind, statusLabel, level, subject }) => ({ id, kind, statusLabel, level, subject })), [
    { id: 'l', kind: 'lessons', statusLabel: 'Draft', level: 'S4', subject: 'Physics' },
    { id: 'k', kind: 'lessons', statusLabel: 'Published', level: 'S4', subject: 'Physics' },
  ]);
});

test("FR-039: an administrator's guides name the paper each solves", async () => {
  const { review: use, asked } = review({
    managed: filters => (filters.type === 'PREMIUM_GUIDE'
      ? [managed('PREMIUM_GUIDE', 'g', { questionPaperId: 'p' }), managed('PREMIUM_GUIDE', 'h', { questionPaperId: null })]
      : [managed('QUESTION_PAPER', 'p', { title: 'Physics Paper 1 (2024)' })]),
  });

  const items = await use.manage('PREMIUM_GUIDE');

  assert.deepEqual(asked(), [['managed', { type: 'PREMIUM_GUIDE' }], ['managed', { type: 'QUESTION_PAPER' }]]);
  assert.deepEqual(items.map(item => item.paper), ['Physics Paper 1 (2024)', null]);
});

test('SRS 4.2: a content creator sees only their own work of that kind', async () => {
  const { review: use, asked } = review({ mine: [resource('LESSON', 'l', { status: 'DRAFT' }), resource('ACADEMIC_MATERIAL', 'm')] });

  const items = await use.manage('LESSON', { own: true });

  assert.deepEqual(asked(), [['mine']]);
  assert.deepEqual(items.map(({ id, statusLabel }) => ({ id, statusLabel })), [{ id: 'l', statusLabel: 'Draft' }]);
});

test("SRS 4.2: a content creator's guides name the published paper each solves", async () => {
  const { review: use, asked } = review({
    mine: [resource('PREMIUM_GUIDE', 'g', { questionPaperId: 'p' }), resource('PREMIUM_GUIDE', 'h', { questionPaperId: 'gone' })],
    describe: (kind, id) => {
      if (id === 'gone') throw apiError(404, 'No resource');
      return resource('QUESTION_PAPER', id, { title: 'Physics Paper 1 (2024)' });
    },
  });

  const items = await use.manage('PREMIUM_GUIDE', { own: true });

  assert.deepEqual(asked(), [['mine'], ['describe', 'question-papers', 'p'], ['describe', 'question-papers', 'gone']]);
  assert.deepEqual(items.map(item => item.paper), ['Physics Paper 1 (2024)', null]);
});

test('FR-051: one item also gives the fields its edit form starts from, as the API holds them', async () => {
  const { review: use } = review({
    managedOne: {
      resource: resource('PREMIUM_GUIDE', 'g', { accessLevel: 'PREMIUM', price: { amount: 15000, currency: 'UGX' }, topicId: 't-1' }),
      origin: 'TEACHER_CREATED', rightsConfirmed: false,
    },
  });

  const item = await use.item('premium-guides', 'g');

  assert.deepEqual(item.fields, {
    title: 'Item g', description: 'About it', educationLevelId: 'l-4', subjectId: 's-2', topicId: 't-1',
    origin: 'TEACHER_CREATED', attribution: 'UNEB', price: '15000',
  });
});

test('A-52: a premium lesson needs no price to be published; a lesson pass opens it', async () => {
  const { review: use } = review({
    managedOne: { resource: resource('LESSON', 'l', { accessLevel: 'PREMIUM', price: null }), origin: 'ORIGINAL', rightsConfirmed: true },
  });

  assert.equal((await use.item('lessons', 'l')).needsPrice, false);
});
