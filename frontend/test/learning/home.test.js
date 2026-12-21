import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createHome, SHOWN } from '../../src/learning/application/home.js';
import { fakeApi } from '../fakes.js';
import { curriculum, guide, lesson, line, material, paper } from './fixtures.js';

const titration = lesson({ id: 'les-2', title: 'Titration', subjectId: 's-2', topicId: null, durationSeconds: 2700 });
const vectors = lesson({ id: 'les-3', title: 'Vectors', topicId: null });

const answers = (changes = {}) => ({
  ...curriculum,
  profile: { userId: 'u-1', displayName: 'Amina', educationLevelId: 'l-4', preferredSubjectIds: ['s-1'] },
  dashboard: {
    recent: [line(lesson(), { resumeAtSeconds: 1714 }), line(paper()), line(titration, { completed: true })],
    saved: [], purchased: [],
  },
  history: [line(lesson(), { resumeAtSeconds: 1714 }), line(paper()), line(titration, { completed: true }), line(vectors)],
  page: ({ type, size }) => ({ items: ({
    QUESTION_PAPER: [paper(), paper({ id: 'pap-3' }), paper({ id: 'pap-4' })],
    PREMIUM_GUIDE: [guide(), guide({ id: 'gui-2', questionPaperId: null }), guide({ id: 'gui-3' })],
    LESSON: [vectors, lesson(), titration, lesson({ id: 'les-4' })],
  }[type]).slice(0, size) }),
  describe: (kind, id) => paper({ id }),
  recommended: [material()],
  ...changes,
});

test('the home screen knows the student\'s class and the subjects to explore (FR-005, SRS 8.1)', async () => {
  const { api } = fakeApi(answers());

  const home = await createHome({ api }).overview();

  assert.deepEqual(home.level, { id: 'l-4', code: 'S4', name: 'Senior Four' });
  assert.deepEqual(home.subjects.map(subject => subject.name), ['Mathematics', 'Chemistry']);
});

test('continue watching holds the recent lessons not completed, the latest first, and the first is where to continue (FR-060, FR-014)', async () => {
  const { api } = fakeApi(answers());

  const home = await createHome({ api }).overview();

  assert.deepEqual(home.watching.map(item => [item.title, item.progress.label]), [['Solving quadratic equations', '68%']]);
  assert.equal(home.continueWith.id, 'les-1');
});

test('with every recent lesson completed there is nothing to continue', async () => {
  const { api } = fakeApi(answers({ dashboard: { recent: [line(titration, { completed: true })], saved: [], purchased: [] } }));

  const home = await createHome({ api }).overview();

  assert.deepEqual([home.watching, home.continueWith], [[], null]);
});

test('the counts come from the whole history: lessons opened and completed (FR-059, FR-061)', async () => {
  const { api } = fakeApi(answers());

  const home = await createHome({ api }).overview();

  assert.deepEqual(home.counts, { opened: 3, completed: 1 });
});

test('free papers, guides and new lessons are the newest at the student\'s class, a few of each (FR-030, FR-041, FR-057)', async () => {
  const { api, calls } = fakeApi(answers());

  const home = await createHome({ api }).overview();

  assert.deepEqual(home.papers.map(item => item.id), ['pap-1', 'pap-3'].slice(0, SHOWN.papers));
  assert.deepEqual(home.guides.map(item => [item.id, item.paper]),
    [['gui-1', 'UCE Mathematics Paper 1 (2023)'], ['gui-2', null]].slice(0, SHOWN.guides));
  assert.deepEqual(home.lessons.map(item => item.id), ['les-3', 'les-1', 'les-2', 'les-4'].slice(0, SHOWN.lessons));
  // NFR-002: only what is shown is asked for
  assert.deepEqual(calls.filter(([method]) => method === 'page').map(([, query]) => query), [
    { type: 'QUESTION_PAPER', educationLevelId: 'l-4', size: SHOWN.papers, accessLevel: 'FREE' },
    { type: 'PREMIUM_GUIDE', educationLevelId: 'l-4', size: SHOWN.guides },
    { type: 'LESSON', educationLevelId: 'l-4', size: SHOWN.lessons },
  ]);
});

test('the recommended materials follow the student\'s class and subjects (FR-058, SRS 8.1)', async () => {
  const { api, calls } = fakeApi(answers());

  const home = await createHome({ api }).overview();

  assert.deepEqual(home.materials.map(item => [item.title, item.detail]), [['Quadratic formula sheet', 'Formula sheet']]);
  assert.deepEqual(calls.find(([method]) => method === 'recommended'), ['recommended', { type: 'ACADEMIC_MATERIAL', limit: SHOWN.materials }]);
});

test('a student who chose no class sees every class, and is asked to choose one (FR-005)', async () => {
  const { api, calls } = fakeApi(answers({ profile: { userId: 'u-1', educationLevelId: null, preferredSubjectIds: [] } }));

  const home = await createHome({ api }).overview();

  assert.equal(home.level, null);
  assert.ok(calls.filter(([method]) => method === 'page').every(([, filters]) => !filters.educationLevelId));
});
