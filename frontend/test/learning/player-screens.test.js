import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindVideoLessonPlayer } from '../../src/learning/ui/player-screens.js';
import { el, fakeDocument } from '../dom.js';

const described = (changes = {}) => ({
  type: 'LESSON', kind: 'lessons', id: 'les-1', noun: 'Lesson', title: 'Solving quadratic equations',
  description: 'Roots from graphs', place: 'Mathematics • S4', duration: '42 min', durationSeconds: 2520,
  access: 'FREE', price: null, ...changes,
});
const loaded = (changes = {}) => ({
  lesson: described(), related: [], locked: false, url: 'https://files.test/les-1.mp4', resumeAt: 860,
  completed: false, saved: false, ...changes,
});

/** A player whose calls are recorded; load answers what the test gives. */
function fakePlayer(answer) {
  const calls = [];
  return {
    calls,
    load: async id => { calls.push(['load', id]); return answer; },
    savePosition: async (lesson, seconds) => { calls.push(['savePosition', lesson.id, seconds]); },
    complete: async lesson => { calls.push(['complete', lesson.id]); },
    favourite: async lesson => { calls.push(['favourite', lesson.id]); },
    unfavourite: async lesson => { calls.push(['unfavourite', lesson.id]); },
  };
}

function playerScreen(player, id = 'les-1') {
  const slot = (tag, name, attributes = {}) => el(tag, { 'data-player': name, ...attributes });
  const video = slot('video', 'video');
  const speed = slot('select', 'speed');
  speed.append(el('option', { value: '1' }, '1.0x'), el('option', { value: '1.25' }, '1.25x'), el('option', { value: '1.5' }, '1.5x'));
  const view = el('section', { 'data-view': 'player' },
    slot('span', 'crumb'), slot('h1', 'title'), slot('span', 'access'), slot('p', 'about'),
    el('div', { 'data-part': 'video' }, video, slot('span', 'resumed', { hidden: '' }), speed,
      slot('p', 'status', { hidden: '' })),
    el('div', { 'data-part': 'locked', hidden: '' }, slot('p', 'locked'), slot('a', 'buy')),
    el('button', { 'data-action': 'favourite', type: 'button' }),
    slot('a', 'transcript', { hidden: '' }),
    el('div', { 'data-list': 'related' }));
  const leaving = [];
  const document = fakeDocument(view);
  return {
    view, video, speed, leaving,
    find: selector => view.querySelector(selector),
    text: name => view.querySelector(`[data-player=${name}]`).text,
    bind: () => bindVideoLessonPlayer(view, { player, id, document, leaving: callback => leaving.push(callback) }),
  };
}

test('the player shows the lesson and plays its video (FR-013)', async () => {
  const screen = playerScreen(fakePlayer(loaded()));

  await screen.bind();

  assert.equal(screen.text('crumb'), 'Solving quadratic equations');
  assert.equal(screen.text('title'), 'Solving quadratic equations');
  assert.equal(screen.text('access'), 'FREE');
  assert.equal(screen.text('about'), 'Mathematics • S4 • 42 min • Roots from graphs');
  assert.equal(screen.video.getAttribute('src'), 'https://files.test/les-1.mp4');
});

test('the video starts where the student stopped, and says so (FR-014)', async () => {
  const screen = playerScreen(fakePlayer(loaded()));
  await screen.bind();

  await screen.video.fire('loadedmetadata');

  assert.equal(screen.video.currentTime, 860);
  assert.equal(screen.text('resumed'), 'Resumed from 14:20');
  assert.equal(screen.find('[data-player=resumed]').hidden, false);
});

test('a lesson never watched starts at the beginning with no note', async () => {
  const screen = playerScreen(fakePlayer(loaded({ resumeAt: 0 })));
  await screen.bind();

  await screen.video.fire('loadedmetadata');

  assert.equal(screen.video.currentTime, undefined);
  assert.equal(screen.find('[data-player=resumed]').hidden, true);
});

test('the speed control changes how fast the lesson plays (FR-015)', async () => {
  const screen = playerScreen(fakePlayer(loaded()));
  await screen.bind();

  screen.speed.value = '1.5';
  await screen.speed.fire('change');

  assert.equal(screen.video.playbackRate, 1.5);
});

test('pausing keeps the place, and so does playing on every 30 seconds (FR-014)', async () => {
  const player = fakePlayer(loaded());
  const screen = playerScreen(player);
  await screen.bind();

  for (const at of [870, 889, 891, 900, 921]) {
    screen.video.currentTime = at;
    await screen.video.fire('timeupdate');
  }
  screen.video.currentTime = 925;
  await screen.video.fire('pause');

  assert.deepEqual(player.calls.filter(([method]) => method === 'savePosition').map(([, , at]) => at), [891, 921, 925]);
});

test('leaving the page keeps the place too (FR-014)', async () => {
  const player = fakePlayer(loaded());
  const screen = playerScreen(player);
  await screen.bind();

  screen.video.currentTime = 1000;
  await Promise.all(screen.leaving.map(callback => callback()));

  assert.deepEqual(player.calls.at(-1), ['savePosition', 'les-1', 1000]);
});

test('a place that cannot be kept does not stop the lesson; the page says so', async () => {
  const player = fakePlayer(loaded());
  player.savePosition = async () => { throw new Error('The server could not be reached.'); };
  const screen = playerScreen(player);
  await screen.bind();

  screen.video.currentTime = 925;
  await screen.video.fire('pause');

  assert.match(screen.find('[role=alert]').text, /Your place in this lesson was not saved: The server could not be reached\./);
});

test('watching to the end completes the lesson (FR-061)', async () => {
  const player = fakePlayer(loaded());
  const screen = playerScreen(player);
  await screen.bind();

  await screen.video.fire('ended');

  assert.deepEqual(player.calls.at(-1), ['complete', 'les-1']);
  assert.equal(screen.find('[data-player=status]').hidden, false);
  assert.match(screen.text('status'), /completed/);
});

test('the favourite button saves the lesson and takes it off again (FR-016)', async () => {
  const player = fakePlayer(loaded());
  const screen = playerScreen(player);
  await screen.bind();
  const button = screen.find('[data-action=favourite]');
  assert.deepEqual([button.text, button.getAttribute('aria-pressed')], ['Save to favourites', 'false']);

  await button.fire('click');
  assert.deepEqual([button.text, button.getAttribute('aria-pressed')], ['Saved to favourites', 'true']);

  await button.fire('click');
  assert.deepEqual(player.calls.slice(-2), [['favourite', 'les-1'], ['unfavourite', 'les-1']]);
  assert.equal(button.text, 'Save to favourites');
});

test('a premium lesson without a running pass leads to a lesson pass, not a video (FR-048, A-52)', async () => {
  const screen = playerScreen(fakePlayer(loaded({ locked: true, url: null, lesson: described({ access: 'PREMIUM', price: null }) })));

  await screen.bind();

  assert.equal(screen.find('[data-part=video]').hidden, true);
  assert.equal(screen.find('[data-part=locked]').hidden, false);
  assert.match(screen.text('locked'), /is a premium lesson\. A lesson pass opens it and every other premium lesson, in every class, for a day, a week or a month\./);
  assert.equal(screen.find('[data-player=buy]').getAttribute('href'),
    '/commerce/pages/purchase-confirmation/PurchaseConfirmation.html?kind=lesson-passes&id=DAILY');
  assert.equal(screen.video.getAttribute('src'), null);
  assert.equal(screen.find('[data-action=favourite]').hidden, true);
});

test('related materials lead to their pages (SRS 8.2)', async () => {
  const screen = playerScreen(fakePlayer(loaded({
    related: [{ type: 'ACADEMIC_MATERIAL', kind: 'materials', id: 'mat-1', noun: 'Material', title: 'Formula sheet', place: 'Mathematics • S4', access: 'FREE' }],
  })));

  await screen.bind();

  const [item] = screen.find('[data-list=related]').children;
  assert.equal(item.getAttribute('href'), '/content/pages/material-details/MaterialDetails.html?id=mat-1');
  assert.match(item.text, /Formula sheet/);
  assert.match(item.text, /Material • Mathematics • S4/);
});

test('a lesson with nothing related says so', async () => {
  const screen = playerScreen(fakePlayer(loaded()));

  await screen.bind();

  assert.match(screen.find('[data-list=related]').text, /No materials on this topic yet/);
});

test('a link without a lesson, or to one that is gone, says the lesson is not available', async () => {
  const missing = fakePlayer(null);
  missing.load = async () => { throw Object.assign(new Error('gone'), { status: 404 }); };
  const screen = playerScreen(missing);

  await screen.bind();

  assert.match(screen.view.text, /This lesson is not available/);
});

test('FR-017: a lesson with a transcript links to it; one without shows no link', async () => {
  const captioned = playerScreen(fakePlayer(loaded({ lesson: described({ transcript: true }) })));
  const silent = playerScreen(fakePlayer(loaded()));

  await captioned.bind();
  await silent.bind();

  const link = captioned.find('[data-player=transcript]');
  assert.deepEqual([link.hidden, link.getAttribute('href')], [false, '/content/pages/lesson-transcript/LessonTranscript.html?id=les-1']);
  assert.equal(silent.find('[data-player=transcript]').hidden, true);
});
