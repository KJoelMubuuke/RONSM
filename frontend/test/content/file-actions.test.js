// The buttons that open, download or preview a resource's file on its details page (FR-013, FR-024, FR-025,
// FR-034, FR-035, FR-043). The file is shown in the page, from a short-lived signed link (SRS 9.3, A-37).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindFileActions } from '../../src/content/ui/file-actions.js';
import { el, fakeDocument, recordingNavigate } from '../dom.js';
import { apiError } from '../fakes.js';

function fakeReading(answers = {}) {
  const asked = [];
  const answer = async (name, ...args) => {
    asked.push([name, ...args]);
    const value = answers[name];
    if (value instanceof Error) throw value;
    return value;
  };
  return {
    asked,
    reading: {
      open: (kind, id) => answer('open', kind, id),
      download: (kind, id, title) => answer('download', kind, id, title),
      preview: id => answer('preview', id),
    },
  };
}

function detailsPage(reading, kind = 'materials', id = 'm', save = async () => {}) {
  const button = name => el('button', { type: 'button', 'data-action': name });
  const view = el('div', {}, Object.assign(el('h1', { 'data-resource': 'title' }), { textContent: 'Physics Paper 1 (2024)' }), button('open'), button('download'), button('preview'), el('div', { 'data-part': 'viewer', hidden: '' }));
  const document = fakeDocument(view);
  const { navigate, visited } = recordingNavigate();
  bindFileActions(view, { reading, kind, id, document, navigate, save });
  const viewer = view.querySelector('[data-part=viewer]');
  return { click: name => view.querySelector(`[data-action=${name}]`).fire('click'), viewer, visited };
}

test('FR-024, FR-034: opening shows the document in the page', async () => {
  const { reading, asked } = fakeReading({ open: { url: 'https://store.test/a.pdf?signed', shownAs: 'pdf' } });
  const page = detailsPage(reading, 'question-papers', 'p');

  await page.click('open');

  const [frame] = page.viewer.querySelectorAll('iframe');
  assert.deepEqual(asked, [['open', 'question-papers', 'p']]);
  assert.equal(frame.getAttribute('src'), 'https://store.test/a.pdf?signed');
  assert.equal(page.viewer.hidden, false);
});

test('FR-013: opening a lesson plays its video, with the player\'s controls', async () => {
  const { reading } = fakeReading({ open: { url: 'https://store.test/v.mp4?signed', shownAs: 'video' } });
  const page = detailsPage(reading, 'lessons', 'l');

  await page.click('open');

  const [video] = page.viewer.querySelectorAll('video');
  assert.equal(video.getAttribute('src'), 'https://store.test/v.mp4?signed');
  assert.ok('controls' in video.attributes);
});

test('FR-023: an image is shown as an image', async () => {
  const { reading } = fakeReading({ open: { url: 'https://store.test/d.png?signed', shownAs: 'image' } });
  const page = detailsPage(reading);

  await page.click('open');

  assert.equal(page.viewer.querySelector('img').getAttribute('src'), 'https://store.test/d.png?signed');
});

test('FR-025, FR-035: downloading saves the file under the title shown, and the student stays on the page', async () => {
  const { reading, asked } = fakeReading({ download: { url: 'https://store.test/p.pdf?signed', fileName: 'Physics Paper 1 (2024).pdf' } });
  const saved = [];
  const page = detailsPage(reading, 'question-papers', 'p', async (url, fileName) => saved.push([url, fileName]));

  await page.click('download');

  assert.deepEqual(asked, [['download', 'question-papers', 'p', 'Physics Paper 1 (2024)']]);
  assert.deepEqual(saved, [['https://store.test/p.pdf?signed', 'Physics Paper 1 (2024).pdf']]);
  assert.deepEqual(page.visited, []);
});

test('a file the page cannot fetch, as when the store does not allow this site, is opened by the browser instead', async () => {
  const { reading } = fakeReading({ download: { url: 'https://store.test/p.pdf?signed', fileName: 'p.pdf' } });
  const page = detailsPage(reading, 'question-papers', 'p', async () => { throw new TypeError('Failed to fetch'); });

  await page.click('download');

  assert.deepEqual(page.visited, ['https://store.test/p.pdf?signed']);
});

test('FR-043: a guide\'s free sample is shown in the page', async () => {
  const { reading, asked } = fakeReading({ preview: { url: 'https://store.test/s.pdf?signed', shownAs: 'pdf' } });
  const page = detailsPage(reading, 'premium-guides', 'g');

  await page.click('preview');

  assert.deepEqual(asked, [['preview', 'g']]);
  assert.equal(page.viewer.querySelector('iframe').getAttribute('src'), 'https://store.test/s.pdf?signed');
});

test('FR-048: a premium resource that was not bought says so; so does a platform without file storage', async () => {
  for (const [error, text] of [[apiError(403), 'This is premium: it opens once it has been bought.'], [apiError(503), 'Files cannot be opened yet. Please try again later.']]) {
    const page = detailsPage(fakeReading({ open: error }).reading);

    await page.click('open');

    assert.equal(page.viewer.text, text);
    assert.equal(page.viewer.hidden, false);
  }
});
