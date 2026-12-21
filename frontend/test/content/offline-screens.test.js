import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindDownloadableMaterials, bindLessonTranscript } from '../../src/content/ui/offline-screens.js';
import { el, fakeDocument } from '../dom.js';

function transcriptPage(loaded) {
  const slot = name => el('a', { 'data-transcript': name });
  const view = el('main', { 'data-view': 'transcript' }, slot('title'), slot('place'), slot('back'), slot('download'), el('div', { 'data-list': 'cues' }));
  return { view, slot: name => view.querySelector(`[data-transcript=${name}]`), bind: id => bindLessonTranscript(view, { transcripts: { load: async () => loaded }, id, document: fakeDocument(view) }) };
}
const loaded = { id: 'les-1', title: 'Solving quadratic equations', place: 'Mathematics • S4', url: 'https://files.example/x.vtt', cues: [{ at: '00:15', seconds: 15, text: 'Welcome.' }] };

test('FR-017: the transcript shows each line with its time, links back to the player and offers the file', async () => {
  const page = transcriptPage(loaded);

  await page.bind('les-1');

  assert.deepEqual([page.slot('title').text, page.slot('place').text], ['Solving quadratic equations', 'Mathematics • S4']);
  assert.equal(page.slot('back').getAttribute('href'), '/learning/pages/video-lesson-player/VideoLessonPlayer.html?id=les-1');
  assert.deepEqual([page.slot('download').getAttribute('href'), page.slot('download').hidden], ['https://files.example/x.vtt', false]);
  assert.match(page.view.querySelector('[data-list=cues]').children[0].text, /00:15.*Welcome\./);
});

test('FR-017: a lesson without a transcript says so and offers no file; a link without an id is not available', async () => {
  const none = transcriptPage({ ...loaded, cues: null, url: null });
  const missing = transcriptPage(loaded);

  await none.bind('les-1');
  await missing.bind(undefined);

  assert.match(none.view.querySelector('[data-list=cues]').text, /no transcript yet/);
  assert.equal(none.slot('download').hidden, true);
  assert.match(missing.view.text, /is not available/);
});

function materialsPage(found) {
  const view = el('main', { 'data-view': 'downloadable' }, el('tbody', { 'data-list': 'downloadable' }));
  return { rows: () => view.querySelector('[data-list=downloadable]').children, bind: () => bindDownloadableMaterials(view, { catalogue: { downloadable: async page => (Array.isArray(found) ? { items: found, total: found.length, more: false } : found(page)) }, document: fakeDocument(view) }) };
}

test('FR-025, SRS 13.1, 13.3: each downloadable material shows its place, size and access, and can be kept offline', async () => {
  const page = materialsPage([{ id: 'mat-1', title: 'Formula sheet', subject: 'Physics', level: 'S4', size: '2.4 MB', access: 'FREE' }]);

  await page.bind();

  const [row] = page.rows();
  assert.match(row.text, /Formula sheet.*Physics • S4.*2\.4 MB.*FREE/);
  assert.deepEqual(row.querySelectorAll('a').map(link => [link.text, link.getAttribute('href')]), [
    ['Formula sheet', '/content/pages/material-details/MaterialDetails.html?id=mat-1'],
    ['Keep Offline', '/learning/pages/download-details/DownloadDetails.html?kind=materials&id=mat-1'],
  ]);
});

test('NFR-002, A-48: the rest of a long list follows on "Show more"', async () => {
  const material = id => ({ id, title: `Sheet ${id}`, subject: 'Physics', level: 'S4', size: '1 MB', access: 'FREE' });
  const page = materialsPage(number => ({ items: [material(`m-${number}`)], total: 2, more: number < 2 }));
  await page.bind();
  assert.match(page.rows()[1].text, /Showing 1 of 2/);

  await page.rows()[1].querySelector('button').fire('click');

  assert.deepEqual(page.rows().map(row => row.querySelector('a').text), ['Sheet m-1', 'Sheet m-2']);
});

test('with none, the list says so', async () => {
  const page = materialsPage([]);

  await page.bind();

  assert.match(page.rows()[0].text, /No downloadable materials yet/);
});
