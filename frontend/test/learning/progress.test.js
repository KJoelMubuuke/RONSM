import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createProgress } from '../../src/learning/application/progress.js';
import { fakeApi } from '../fakes.js';
import { curriculum, guide, lesson, line, material, paper } from './fixtures.js';

const titration = lesson({ id: 'les-2', title: 'Titration', subjectId: 's-2', topicId: null, durationSeconds: 2700 });

test('progress counts the lessons opened and completed, and the resources saved (FR-059, FR-061, FR-063)', async () => {
  const { api } = fakeApi({
    ...curriculum,
    history: [line(lesson(), { resumeAtSeconds: 1714 }), line(paper()), line(titration, { completed: true })],
    saved: [material(), paper(), guide()],
  });

  const overview = await createProgress({ api }).overview();

  assert.deepEqual([overview.opened, overview.completed, overview.saved], [2, 1, 3]);
});

test('the lessons are listed latest first, each with how far it got and the day it was last opened (FR-060, FR-014)', async () => {
  const { api } = fakeApi({
    ...curriculum,
    history: [line(lesson(), { resumeAtSeconds: 1714, lastAccessedAt: '2026-12-14T08:00:00Z' }),
      line(titration, { completed: true, lastAccessedAt: '2026-12-12T08:00:00Z' })],
    saved: [],
  });

  const { lessons } = await createProgress({ api }).overview();

  assert.deepEqual(lessons.map(item => [item.title, item.place, item.progress.label, item.opened]), [
    ['Solving quadratic equations', 'Mathematics • S4', '68%', '14 Dec 2026'],
    ['Titration', 'Chemistry • S4', 'Completed', '12 Dec 2026'],
  ]);
});

test('the other resources opened are listed apart, latest first (FR-060)', async () => {
  const { api } = fakeApi({
    ...curriculum,
    history: [line(material(), { lastAccessedAt: '2026-12-14T09:00:00Z' }), line(lesson()), line(paper())],
    saved: [],
  });

  const { others } = await createProgress({ api }).overview();

  assert.deepEqual(others.map(item => [item.noun, item.title, item.opened]),
    [['Material', 'Quadratic formula sheet', '14 Dec 2026'], ['Question Paper', 'UCE Mathematics Paper 1 (2023)', '14 Dec 2026']]);
});

test('a student who opened nothing has nothing to show', async () => {
  const { api } = fakeApi({ ...curriculum, history: [], saved: [] });

  const overview = await createProgress({ api }).overview();

  assert.deepEqual(overview, { opened: 0, completed: 0, saved: 0, lessons: [], others: [] });
});
