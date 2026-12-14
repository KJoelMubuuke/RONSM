import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindDownloadDetails, bindMyDownloads } from '../../src/learning/ui/download-screens.js';
import { el, fakeDocument, recordingNavigate } from '../dom.js';
import { apiError } from '../fakes.js';

const DETAILS = '/learning/pages/download-details/DownloadDetails.html';
const MY_DOWNLOADS = '/learning/pages/my-downloads/MyDownloads.html';

const copy = (changes = {}) => ({
  kind: 'question-papers', id: 'pap-1', title: 'UCE Mathematics Paper 1 (2023)', noun: 'Question Paper', place: 'Mathematics • S4',
  access: 'FREE', status: 'ready', fileType: 'PDF', size: '2.4 MB', saved: '14 Dec 2026', ...changes,
});
const resource = (changes = {}) => ({
  kind: 'question-papers', id: 'pap-1', title: 'UCE Mathematics Paper 1 (2023)', noun: 'Question Paper', place: 'Mathematics • S4',
  downloadable: true, ...changes,
});

/** A downloads use case that answers from the given state and records what the screen asked of it. */
function fakeDownloads({ list = { copies: [copy()], used: '2.4 MB', ready: 1, withdrawn: [] }, details = { copy: copy(), resource: resource() }, keep } = {}) {
  const calls = [];
  return {
    calls,
    list: async () => { calls.push(['list']); return list; },
    details: async (...args) => { calls.push(['details', ...args]); return details; },
    file: async () => 'the file',
    keep: async (...args) => { calls.push(['keep', ...args]); if (keep) throw keep; return copy(); },
    forget: async (...args) => { calls.push(['forget', ...args]); },
  };
}

function myDownloads(downloads) {
  const slot = name => el('span', { 'data-downloads': name });
  const view = el('main', { 'data-view': 'downloads' }, slot('used'), slot('ready'),
    el('p', { 'data-downloads': 'withdrawn', hidden: '' }), el('tbody', { 'data-list': 'downloads' }));
  const document = fakeDocument(view);
  return {
    view,
    slot: name => view.querySelector(`[data-downloads=${name}]`),
    rows: () => view.querySelector('[data-list=downloads]').children,
    bind: () => bindMyDownloads(view, { downloads, document }),
  };
}

test('My Downloads says the space used and how many copies are ready offline (SRS 13.3)', async () => {
  const screen = myDownloads(fakeDownloads());

  await screen.bind();

  assert.deepEqual([screen.slot('used').text, screen.slot('ready').text], ['2.4 MB', 'Offline Ready (1 file)']);
  assert.equal(screen.slot('withdrawn').hidden, true);
});

test('each copy shows its kind, type and size, that it is ready, and leads to its details (SRS 7.6, 13.3)', async () => {
  const screen = myDownloads(fakeDownloads());

  await screen.bind();

  const [row] = screen.rows();
  assert.match(row.text, /UCE Mathematics Paper 1 \(2023\)/);
  assert.match(row.text, /Question Paper • PDF • 2\.4 MB/);
  assert.match(row.text, /Offline Ready/);
  assert.equal(row.querySelector('a').getAttribute('href'), `${DETAILS}?kind=question-papers&id=pap-1`);
});

test('a failed copy says so and is retried from the list (SRS 13.3)', async () => {
  const downloads = fakeDownloads({ list: { copies: [copy({ status: 'failed', fileType: '', size: '' })], used: '', ready: 0, withdrawn: [] } });
  const screen = myDownloads(downloads);
  await screen.bind();
  const [row] = screen.rows();
  assert.match(row.text, /Download failed/);

  await row.querySelector('[data-action=retry]').fire('click');

  assert.deepEqual(downloads.calls.filter(([name]) => name !== 'list'), [['keep', 'question-papers', 'pap-1']]);
  assert.equal(downloads.calls.filter(([name]) => name === 'list').length, 2);
});

test('a copy is deleted from the list, and the list is shown again (SRS 13.3)', async () => {
  const downloads = fakeDownloads();
  const screen = myDownloads(downloads);
  await screen.bind();

  await screen.rows()[0].querySelector('[data-action=delete]').fire('click');

  assert.deepEqual(downloads.calls.slice(1), [['forget', 'question-papers', 'pap-1'], ['list']]);
});

test('copies whose purchase ended are named as removed, and an empty list says how to keep one (A-39)', async () => {
  const screen = myDownloads(fakeDownloads({ list: { copies: [], used: '', ready: 0, withdrawn: ['Worked answers'] } }));

  await screen.bind();

  assert.equal(screen.slot('withdrawn').hidden, false);
  assert.match(screen.slot('withdrawn').text, /Worked answers/);
  assert.deepEqual([screen.slot('used').text, screen.slot('ready').text], ['0 KB', 'Offline Ready (0 files)']);
  assert.match(screen.rows()[0].text, /Nothing kept offline yet/);
});

function downloadDetails(downloads) {
  const slot = name => el('p', { 'data-download': name });
  const view = el('main', { 'data-view': 'download' }, slot('crumb'), slot('title'), slot('state'), slot('about'), slot('problem'),
    el('a', { 'data-action': 'open', hidden: '' }), el('button', { 'data-action': 'keep', hidden: '' }),
    el('button', { 'data-action': 'delete', hidden: '' }), el('a', { 'data-download': 'online' }));
  const document = fakeDocument(view);
  const { navigate, visited } = recordingNavigate();
  return {
    view, visited,
    text: name => view.querySelector(`[data-download=${name}]`).text,
    action: name => view.querySelector(`[data-action=${name}]`),
    bind: () => bindDownloadDetails(view, { downloads, kind: 'question-papers', id: 'pap-1', document, navigate, toUrl: file => `blob:${file}` }),
  };
}

test('a ready copy says its type, size and day, and opens from this device (SRS 7.6, 13.3)', async () => {
  const screen = downloadDetails(fakeDownloads());

  await screen.bind();

  assert.deepEqual([screen.text('crumb'), screen.text('title'), screen.text('state')],
    ['UCE Mathematics Paper 1 (2023)', 'UCE Mathematics Paper 1 (2023)', 'Offline Ready']);
  assert.match(screen.text('about'), /File type: PDF • Size: 2\.4 MB • Kept on 14 Dec 2026/);
  assert.deepEqual([screen.action('open').hidden, screen.action('open').getAttribute('href')], [false, 'blob:the file']);
  assert.deepEqual([screen.action('keep').hidden, screen.action('delete').hidden], [true, false]);
  assert.equal(screen.view.querySelector('[data-download=online]').getAttribute('href'),
    '/content/pages/question-paper-details/QuestionPaperDetails.html?id=pap-1');
});

test('deleting a copy goes back to My Downloads (SRS 13.3)', async () => {
  const downloads = fakeDownloads();
  const screen = downloadDetails(downloads);
  await screen.bind();

  await screen.action('delete').fire('click');

  assert.deepEqual([downloads.calls.at(-1), screen.visited], [['forget', 'question-papers', 'pap-1'], [MY_DOWNLOADS]]);
});

test('a resource not kept yet offers to keep a copy, and keeping it shows the copy (FR-025, FR-035)', async () => {
  const downloads = fakeDownloads({ details: { copy: null, resource: resource() } });
  const screen = downloadDetails(downloads);
  await screen.bind();
  assert.deepEqual([screen.text('state'), screen.action('keep').hidden, screen.action('keep').text], ['Not kept offline', false, 'Keep Offline Copy']);

  await screen.action('keep').fire('click');

  assert.deepEqual(downloads.calls.filter(([name]) => name === 'keep'), [['keep', 'question-papers', 'pap-1']]);
  assert.equal(downloads.calls.filter(([name]) => name === 'details').length, 2);
});

test('a failed copy is retried from its details (SRS 13.3)', async () => {
  const screen = downloadDetails(fakeDownloads({ details: { copy: copy({ status: 'failed' }), resource: resource() } }));

  await screen.bind();

  assert.deepEqual([screen.text('state'), screen.action('keep').text, screen.action('open').hidden], ['Download failed', 'Retry Download', true]);
});

test('a refusal to keep a copy is said on the page (FR-045)', async () => {
  const screen = downloadDetails(fakeDownloads({ details: { copy: null, resource: resource() }, keep: apiError(403, 'Buy this guide first.') }));
  await screen.bind();

  await screen.action('keep').fire('click');

  assert.equal(screen.text('problem'), 'Buy this guide first.');
});

test('a resource that cannot be kept says it needs an internet connection (SRS 7.6, 13.3)', async () => {
  const screen = downloadDetails(fakeDownloads({ details: { copy: null, resource: resource({ downloadable: false, noun: 'Lesson' }) } }));

  await screen.bind();

  assert.equal(screen.text('state'), 'Online only');
  assert.match(screen.text('about'), /needs an internet connection/);
  assert.equal(screen.action('keep').hidden, true);
});

test('with no copy and no such resource, the page says it is not available', async () => {
  const screen = downloadDetails(fakeDownloads({ details: { copy: null, resource: null } }));

  await screen.bind();

  assert.match(screen.view.text, /is not available/);
});
