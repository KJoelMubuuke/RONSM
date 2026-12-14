import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createLibrary } from '../../src/learning/application/library.js';
import { apiError, fakeApi } from '../fakes.js';
import { curriculum, guide, lesson, line, material, paper } from './fixtures.js';

test('favourite lessons are the saved lessons, in the order saved, with how far each got (FR-016, FR-014)', async () => {
  const quadratics = lesson();
  const titration = lesson({ id: 'les-2', title: 'Titration', subjectId: 's-2', topicId: null, durationSeconds: 2700 });
  const { api } = fakeApi({
    ...curriculum,
    saved: [quadratics, paper(), titration],
    history: [line(titration, { completed: true }), line(quadratics, { resumeAtSeconds: 1714 })],
  });

  const favourites = await createLibrary({ api }).favouriteLessons();

  assert.deepEqual(favourites.map(item => [item.title, item.place, item.duration, item.topic, item.progress.label]), [
    ['Solving quadratic equations', 'Mathematics • S4', '42 min', 'Quadratic Equations', '68%'],
    ['Titration', 'Chemistry • S4', '45 min', '', 'Completed'],
  ]);
});

test('a favourite lesson never opened has not started', async () => {
  const { api } = fakeApi({ ...curriculum, saved: [lesson()], history: [] });

  const [favourite] = await createLibrary({ api }).favouriteLessons();

  assert.equal(favourite.progress.label, 'Not started');
});

test('removing a favourite unsaves the lesson (FR-016, FR-063)', async () => {
  const { api, calls } = fakeApi({ unsave: undefined });

  await createLibrary({ api }).forget({ kind: 'lessons', id: 'les-1' });

  assert.deepEqual(calls, [['unsave', 'lessons', 'les-1']]);
});

test('the library holds what was bought, each guide with the paper it solves (FR-046, FR-039)', async () => {
  const { api, calls } = fakeApi({
    ...curriculum,
    purchased: [guide()],
    saved: [lesson(), material()],
    describe: (kind, id) => paper({ id }),
  });

  const shelves = await createLibrary({ api }).shelves();

  assert.deepEqual(shelves.purchased.map(item => [item.title, item.place, item.paper]),
    [['Worked answers', 'Mathematics • S4', 'UCE Mathematics Paper 1 (2023)']]);
  assert.ok(calls.some(call => call[0] === 'describe' && call[1] === 'question-papers' && call[2] === 'pap-1'));
});

test('the library counts the saved lessons and lists the other saved resources (FR-063)', async () => {
  const { api } = fakeApi({
    ...curriculum, purchased: [], saved: [lesson(), material(), paper(), lesson({ id: 'les-2' })],
  });

  const shelves = await createLibrary({ api }).shelves();

  assert.equal(shelves.savedLessons, 2);
  assert.deepEqual(shelves.saved.map(item => [item.noun, item.title]),
    [['Material', 'Quadratic formula sheet'], ['Question Paper', 'UCE Mathematics Paper 1 (2023)']]);
});

test('a guide whose paper the student cannot see any more names no paper', async () => {
  const { api } = fakeApi({ ...curriculum, purchased: [guide()], saved: [], describe: apiError(404) });

  const shelves = await createLibrary({ api }).shelves();

  assert.equal(shelves.purchased[0].paper, null);
});

test('a guide for no paper, and a bought lesson, ask for no paper', async () => {
  const { api, calls } = fakeApi({
    ...curriculum, purchased: [guide({ questionPaperId: null }), lesson({ accessLevel: 'PREMIUM' })], saved: [],
  });

  const shelves = await createLibrary({ api }).shelves();

  assert.deepEqual(shelves.purchased.map(item => item.paper), [null, null]);
  assert.ok(!calls.some(([method]) => method === 'describe'));
});
