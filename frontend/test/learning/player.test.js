import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createPlayer } from '../../src/learning/application/player.js';
import { apiError, fakeApi } from '../fakes.js';
import { curriculum, lesson, material, paper } from './fixtures.js';

const answers = (changes = {}) => ({
  ...curriculum,
  describe: lesson(),
  open: { type: 'LESSON', id: 'les-1', storageKey: 'videos/les-1.mp4', downloadAllowed: false, url: 'https://files.test/les-1.mp4' },
  progress: { lessonId: 'les-1', positionSeconds: 860, completed: false, completedAt: null },
  saved: [],
  search: ({ type }) => (type === 'ACADEMIC_MATERIAL' ? [material()] : [paper({ topicId: 't-1' })]),
  ...changes,
});

test('a lesson plays from its video, where the student stopped (FR-013, FR-014)', async () => {
  const { api } = fakeApi(answers());

  const playing = await createPlayer({ api }).load('les-1');

  assert.equal(playing.lesson.title, 'Solving quadratic equations');
  assert.equal(playing.lesson.place, 'Mathematics • S4');
  assert.equal(playing.url, 'https://files.test/les-1.mp4');
  assert.equal(playing.resumeAt, 860);
  assert.equal(playing.completed, false);
  assert.equal(playing.locked, false);
});

test('the lesson is opened before its progress is read, so the viewing is recorded first (FR-059, A-28)', async () => {
  const { api, calls } = fakeApi(answers());

  await createPlayer({ api }).load('les-1');

  const order = calls.map(([method]) => method);
  assert.ok(order.indexOf('open') < order.indexOf('progress'));
  assert.deepEqual(calls.find(([method]) => method === 'open'), ['open', 'lessons', 'les-1']);
});

test('a completed lesson plays again from the start (FR-061)', async () => {
  const { api } = fakeApi(answers({ progress: { lessonId: 'les-1', positionSeconds: 2520, completed: true, completedAt: '2026-12-13T08:00:00Z' } }));

  const playing = await createPlayer({ api }).load('les-1');

  assert.deepEqual([playing.resumeAt, playing.completed], [0, true]);
});

test('the player knows whether the lesson is a favourite (FR-016)', async () => {
  const { api } = fakeApi(answers({ saved: [paper(), lesson()] }));

  assert.equal((await createPlayer({ api }).load('les-1')).saved, true);
});

test('related materials are the materials and papers on the lesson\'s topic (SRS 8.2, FR-011)', async () => {
  const { api, calls } = fakeApi(answers());

  const playing = await createPlayer({ api }).load('les-1');

  assert.deepEqual(playing.related.map(item => [item.noun, item.title]),
    [['Material', 'Quadratic formula sheet'], ['Question Paper', 'UCE Mathematics Paper 1 (2023)']]);
  assert.deepEqual(calls.filter(([method]) => method === 'search').map(([, filters]) => filters),
    [{ type: 'ACADEMIC_MATERIAL', topicId: 't-1' }, { type: 'QUESTION_PAPER', topicId: 't-1' }]);
});

test('a lesson with no topic has no related materials', async () => {
  const { api, calls } = fakeApi(answers({ describe: lesson({ topicId: null }) }));

  const playing = await createPlayer({ api }).load('les-1');

  assert.deepEqual(playing.related, []);
  assert.ok(!calls.some(([method]) => method === 'search'));
});

test('a premium lesson not bought is locked: no video and no progress, but its price (FR-048, FR-044)', async () => {
  const { api, calls } = fakeApi(answers({
    describe: lesson({ accessLevel: 'PREMIUM', price: { amount: 5000, currency: 'UGX' } }), open: apiError(403),
  }));

  const playing = await createPlayer({ api }).load('les-1');

  assert.deepEqual([playing.locked, playing.url, playing.lesson.price], [true, null, 'UGX 5,000']);
  assert.ok(!calls.some(([method]) => method === 'progress'));
});

test('a position is saved in whole seconds, never past the lesson\'s end (FR-014)', async () => {
  const { api, calls } = fakeApi({ savePosition: undefined });
  const player = createPlayer({ api });

  await player.savePosition(lesson(), 860.7);
  await player.savePosition(lesson(), 2520.4);

  assert.deepEqual(calls, [['savePosition', 'les-1', 860], ['savePosition', 'les-1', 2520]]);
});

test('finishing, saving and unsaving a lesson ask the API (FR-061, FR-016)', async () => {
  const { api, calls } = fakeApi({ complete: undefined, save: undefined, unsave: undefined });
  const player = createPlayer({ api });

  await player.complete(lesson());
  await player.favourite(lesson());
  await player.unfavourite(lesson());

  assert.deepEqual(calls, [['complete', 'les-1'], ['save', 'lessons', 'les-1'], ['unsave', 'lessons', 'les-1']]);
});
