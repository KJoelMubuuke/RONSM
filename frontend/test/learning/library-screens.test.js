import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindFavouriteLessons, bindMyLibrary } from '../../src/learning/ui/library-screens.js';
import { el, fakeDocument } from '../dom.js';

const PLAYER = '/learning/pages/video-lesson-player/VideoLessonPlayer.html';

const favourite = (changes = {}) => ({
  type: 'LESSON', kind: 'lessons', id: 'les-1', noun: 'Lesson', title: 'Solving quadratic equations',
  place: 'Mathematics • S4', duration: '42 min', topic: 'Quadratic Equations', access: 'FREE',
  progress: { percent: 68, label: '68%', completed: false, resumeAt: 1714 }, ...changes,
});

function favouritesScreen(library) {
  const list = el('div', { 'data-list': 'favourites' });
  const view = el('section', { 'data-view': 'favourites' }, list);
  const document = fakeDocument(view);
  return { view, list, bind: () => bindFavouriteLessons(view, { library, document }) };
}

test('each favourite lesson shows where it sits, its topic and how far it got, and leads to the player (FR-016, FR-014)', async () => {
  const screen = favouritesScreen({ favouriteLessons: async () => [favourite()] });

  await screen.bind();

  const [card] = screen.list.children;
  assert.match(card.text, /Mathematics • S4 • 42 min/);
  assert.match(card.text, /Solving quadratic equations/);
  assert.match(card.text, /Topic: Quadratic Equations/);
  assert.match(card.text, /FREE/);
  assert.equal(card.querySelector('[data-part=bar]').getAttribute('style'), 'width:68%');
  assert.equal(card.querySelector('[data-part=progress]').text, '68%');
  const watch = card.querySelector('a');
  assert.equal(watch.text, 'Continue Watching');
  assert.equal(watch.getAttribute('href'), `${PLAYER}?id=les-1`);
});

test('a lesson not started is watched from the start, a completed one watched again', async () => {
  const screen = favouritesScreen({
    favouriteLessons: async () => [
      favourite({ progress: { percent: 0, label: 'Not started', completed: false, resumeAt: 0 } }),
      favourite({ id: 'les-2', progress: { percent: 100, label: 'Completed', completed: true, resumeAt: 0 } }),
    ],
  });

  await screen.bind();

  assert.deepEqual(screen.list.children.map(card => card.querySelector('a').text), ['Watch Lesson', 'Watch Again']);
});

test('a student with no favourite lessons is told how to add some', async () => {
  const screen = favouritesScreen({ favouriteLessons: async () => [] });

  await screen.bind();

  assert.match(screen.list.text, /No favourite lessons yet/);
});

test('removing a favourite takes it off the page (FR-016, FR-063)', async () => {
  const forgotten = [];
  const screen = favouritesScreen({
    favouriteLessons: async () => [favourite(), favourite({ id: 'les-2', title: 'Titration' })],
    forget: async item => { forgotten.push(item.id); },
  });
  await screen.bind();

  const remove = screen.list.children[0].querySelector('button');
  assert.equal(remove.getAttribute('aria-label'), 'Remove “Solving quadratic equations” from favourites');
  await remove.fire('click');

  assert.deepEqual(forgotten, ['les-1']);
  assert.deepEqual(screen.list.children.map(card => card.querySelector('h3').text), ['Titration']);
});

test('a favourite that cannot be removed stays, and the page says why', async () => {
  const screen = favouritesScreen({
    favouriteLessons: async () => [favourite()],
    forget: async () => { throw new Error('The server could not be reached.'); },
  });
  await screen.bind();

  await screen.list.children[0].querySelector('button').fire('click');

  assert.equal(screen.list.children.length, 1);
  assert.equal(screen.view.querySelector('[role=alert]').text, 'The server could not be reached.');
});

const bought = (changes = {}) => ({
  type: 'PREMIUM_GUIDE', kind: 'premium-guides', id: 'gui-1', noun: 'Guide', title: 'Worked answers',
  place: 'Mathematics • S4', access: 'PREMIUM', downloadable: true, paper: 'UCE Mathematics Paper 1 (2023)', ...changes,
});
const kept = (changes = {}) => ({
  type: 'ACADEMIC_MATERIAL', kind: 'materials', id: 'mat-1', noun: 'Material', title: 'Quadratic formula sheet',
  place: 'Mathematics • S4', access: 'FREE', downloadable: true, ...changes,
});

function libraryScreen(library) {
  const tab = name => el('span', { 'data-library': name });
  const view = el('section', { 'data-view': 'library' },
    tab('purchased-tab'), tab('lessons-tab'), tab('saved-tab'),
    el('div', { 'data-list': 'purchased' }), el('div', { 'data-list': 'saved' }));
  const document = fakeDocument(view);
  return { view, list: name => view.querySelector(`[data-list=${name}]`), bind: () => bindMyLibrary(view, { library, document }) };
}

test('the library counts what was bought and saved in its tabs (FR-046, FR-063)', async () => {
  const screen = libraryScreen({ shelves: async () => ({ purchased: [bought()], savedLessons: 2, saved: [kept(), kept({ id: 'mat-2' })] }) });

  await screen.bind();

  assert.equal(screen.view.querySelector('[data-library=purchased-tab]').text, 'Purchased (1)');
  assert.equal(screen.view.querySelector('[data-library=lessons-tab]').text, 'Saved Lessons (2)');
  assert.equal(screen.view.querySelector('[data-library=saved-tab]').text, 'Saved Materials (2)');
});

test('each purchase names the paper it solves, opens on its page and can be kept offline (FR-046, FR-047, SRS 13.2)', async () => {
  const screen = libraryScreen({ shelves: async () => ({ purchased: [bought()], savedLessons: 0, saved: [] }) });

  await screen.bind();

  const [card] = screen.list('purchased').children;
  assert.match(card.text, /Mathematics • S4/);
  assert.match(card.text, /Purchased/);
  assert.match(card.text, /Worked answers/);
  assert.match(card.text, /Solves UCE Mathematics Paper 1 \(2023\)/);
  const [open, offline] = card.querySelectorAll('a');
  assert.deepEqual([open.text, open.getAttribute('href')], ['Open Guide', '/content/pages/premium-guide-details/PremiumGuideDetails.html?id=gui-1']);
  assert.deepEqual([offline.text, offline.getAttribute('href')],
    ['Offline Copy', '/learning/pages/download-details/DownloadDetails.html?kind=premium-guides&id=gui-1']);
});

test('a purchase that cannot be downloaded, such as a lesson, offers no offline copy', async () => {
  const screen = libraryScreen({
    shelves: async () => ({ purchased: [bought({ type: 'LESSON', kind: 'lessons', noun: 'Lesson', downloadable: false, paper: null })], savedLessons: 0, saved: [] }),
  });

  await screen.bind();

  const [card] = screen.list('purchased').children;
  assert.deepEqual(card.querySelectorAll('a').map(link => link.text), ['Open Lesson']);
  assert.doesNotMatch(card.text, /Solves/);
});

test('saved materials open on their page and can be removed (FR-026, FR-063)', async () => {
  const forgotten = [];
  const screen = libraryScreen({
    shelves: async () => ({ purchased: [], savedLessons: 0, saved: [kept(), kept({ id: 'pap-1', kind: 'question-papers', noun: 'Question Paper', title: 'UCE 2023' })] }),
    forget: async item => { forgotten.push(item.id); },
  });
  await screen.bind();

  const [first] = screen.list('saved').children;
  assert.match(first.text, /Material • Mathematics • S4/);
  assert.equal(first.querySelector('a').getAttribute('href'), '/content/pages/material-details/MaterialDetails.html?id=mat-1');
  await first.querySelector('button').fire('click');

  assert.deepEqual(forgotten, ['mat-1']);
  assert.deepEqual(screen.list('saved').children.map(card => card.querySelector('h3').text), ['UCE 2023']);
  assert.equal(screen.view.querySelector('[data-library=saved-tab]').text, 'Saved Materials (1)');
});

test('an empty library says how it fills', async () => {
  const screen = libraryScreen({ shelves: async () => ({ purchased: [], savedLessons: 0, saved: [] }) });

  await screen.bind();

  assert.match(screen.list('purchased').text, /Nothing bought yet/);
  assert.match(screen.list('saved').text, /No saved materials yet/);
});
