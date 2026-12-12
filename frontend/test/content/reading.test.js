import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createReading } from '../../src/content/application/reading.js';
import { fakeApi } from '../fakes.js';

const delivery = (storageKey, url = `https://store.test/${storageKey}?signed`) => ({ type: 'X', id: 'x', storageKey, downloadAllowed: true, url });

test('FR-024, FR-034: opening a document gives its signed link, to be shown as a document', async () => {
  const { api, calls } = fakeApi({ open: delivery('documents/a.pdf') });

  assert.deepEqual(await createReading({ api }).open('materials', 'm'), { url: 'https://store.test/documents/a.pdf?signed', shownAs: 'document' });
  assert.deepEqual(calls, [['open', 'materials', 'm']]);
});

test('FR-013: a lesson is always shown as a video; an image as an image', async () => {
  const lessons = createReading({ api: fakeApi({ open: delivery('videos/no-ending') }).api });
  const images = createReading({ api: fakeApi({ open: delivery('documents/b.JPG') }).api });

  assert.equal((await lessons.open('lessons', 'l')).shownAs, 'video');
  assert.equal((await images.open('materials', 'm')).shownAs, 'image');
});

test('FR-025, FR-035: downloading gives the signed link to the file', async () => {
  const { api, calls } = fakeApi({ download: delivery('documents/p.pdf') });

  assert.equal(await createReading({ api }).download('question-papers', 'p'), 'https://store.test/documents/p.pdf?signed');
  assert.deepEqual(calls, [['download', 'question-papers', 'p']]);
});

test('FR-043: a guide\'s preview is shown as a document', async () => {
  const { api } = fakeApi({ preview: { storageKey: 'documents/s.pdf', url: 'https://store.test/s' } });

  assert.deepEqual(await createReading({ api }).preview('g'), { url: 'https://store.test/s', shownAs: 'document' });
});
