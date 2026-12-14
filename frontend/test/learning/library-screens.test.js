import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindFavouriteLessons } from '../../src/learning/ui/library-screens.js';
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
