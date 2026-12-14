import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindLearningProgress } from '../../src/learning/ui/progress-screens.js';
import { el, fakeDocument } from '../dom.js';

const PLAYER = '/learning/pages/video-lesson-player/VideoLessonPlayer.html';

const watched = (changes = {}) => ({
  type: 'LESSON', kind: 'lessons', id: 'les-1', noun: 'Lesson', title: 'Solving quadratic equations',
  place: 'Mathematics • S4', opened: '14 Dec 2026', progress: { percent: 68, label: '68%', completed: false, resumeAt: 1714 },
  ...changes,
});
const overview = (changes = {}) => ({ opened: 2, completed: 1, saved: 3, lessons: [watched()], others: [], ...changes });

function progressScreen(progress) {
  const slot = name => el('p', { 'data-progress': name });
  const view = el('section', { 'data-view': 'progress' },
    slot('opened'), slot('completed'), slot('saved'), el('div', { 'data-list': 'lessons' }), el('div', { 'data-list': 'others' }));
  const document = fakeDocument(view);
  return {
    view,
    text: name => view.querySelector(`[data-progress=${name}]`).text,
    list: name => view.querySelector(`[data-list=${name}]`),
    bind: () => bindLearningProgress(view, { progress, document }),
  };
}

test('the counts say how many lessons were opened and completed, and how much is saved (FR-059, FR-061, FR-063)', async () => {
  const screen = progressScreen({ overview: async () => overview() });

  await screen.bind();

  assert.deepEqual([screen.text('opened'), screen.text('completed'), screen.text('saved')], ['2', '1 / 2', '3']);
});

test('each lesson says where it sits and how far it got, and resumes in the player (FR-060, FR-014)', async () => {
  const screen = progressScreen({ overview: async () => overview() });

  await screen.bind();

  const [row] = screen.list('lessons').children;
  assert.match(row.text, /Solving quadratic equations/);
  assert.match(row.text, /Mathematics • S4 • 68% complete • Last opened 14 Dec 2026/);
  const resume = row.querySelector('a');
  assert.deepEqual([resume.text, resume.getAttribute('href')], ['Resume', `${PLAYER}?id=les-1`]);
});

test('a completed lesson says so and is watched again; one opened but not watched is started', async () => {
  const screen = progressScreen({
    overview: async () => overview({
      lessons: [
        watched({ progress: { percent: 100, label: 'Completed', completed: true, resumeAt: 2520 } }),
        watched({ id: 'les-2', progress: { percent: 0, label: 'Started', completed: false, resumeAt: 0 } }),
      ],
    }),
  });

  await screen.bind();

  const [done, started] = screen.list('lessons').children;
  assert.match(done.text, /Mathematics • S4 • Completed/);
  assert.equal(done.querySelector('a').text, 'Watch Again');
  assert.match(started.text, /Mathematics • S4 • Started/);
  assert.equal(started.querySelector('a').text, 'Watch');
});

test('the other resources opened lead back to their pages (FR-060)', async () => {
  const screen = progressScreen({
    overview: async () => overview({
      others: [{ type: 'QUESTION_PAPER', kind: 'question-papers', id: 'pap-1', noun: 'Question Paper', title: 'UCE 2023', place: 'Mathematics • S4', opened: '13 Dec 2026' }],
    }),
  });

  await screen.bind();

  const [row] = screen.list('others').children;
  assert.match(row.text, /Question Paper • Mathematics • S4 • Last opened 13 Dec 2026/);
  assert.deepEqual([row.querySelector('a').text, row.querySelector('a').getAttribute('href')],
    ['Open', '/content/pages/question-paper-details/QuestionPaperDetails.html?id=pap-1']);
});

test('with nothing opened yet, the page says where to start', async () => {
  const screen = progressScreen({ overview: async () => overview({ opened: 0, completed: 0, saved: 0, lessons: [] }) });

  await screen.bind();

  assert.equal(screen.text('completed'), '0 / 0');
  assert.match(screen.list('lessons').text, /No lessons watched yet/);
  assert.match(screen.list('others').text, /Nothing else opened yet/);
});
