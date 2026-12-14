// Use cases: adding content (FR-018, FR-027, FR-037, FR-039, SRS 14.2). Each file goes from the browser straight to
// storage through a signed link (SRS 9.3, A-37); the API then records the resource as a draft, and it is submitted
// for review.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createAuthoring } from '../../src/content/application/authoring.js';
import { apiError, fakeApi } from '../fakes.js';

const pdf = { name: 'Sheet.PDF', type: 'application/pdf', size: 1200 };
const sample = { name: 'sample.pdf', type: 'application/pdf', size: 300 };
const mp4 = { name: 'refraction.mp4', type: 'video/mp4', size: 9000 };
const vtt = { name: 'refraction.vtt', type: '', size: 200 };
const common = { description: 'All of optics', educationLevelId: 'l-4', subjectId: 's-2', topicId: '', origin: 'ORIGINAL', attribution: 'RONSM' };
const details = (title, changes = {}) => ({ title, description: 'All of optics', educationLevelId: 'l-4', subjectId: 's-2', topicId: null, origin: 'ORIGINAL', attribution: 'RONSM', ...changes });
const fields = { ...common, title: ' Optics formula sheet ', materialType: 'FORMULA_SHEET', access: 'FREE', price: '' };
const upload = { storageKey: 'documents/u.pdf', uploadUrl: 'https://store.test/documents/u.pdf?signed', expiresAt: '2026-12-12T16:00:00Z', format: 'PDF' };
const stored = { storageKey: 'documents/u.pdf', format: 'PDF', sizeBytes: 1200 };

/** Storage answers each upload with a new key: documents/1.pdf, videos/2.mp4, transcripts/3.vtt, ... */
function numberedUploads() {
  let count = 0;
  const folders = { DOCUMENT: ['documents', 'pdf', 'PDF'], VIDEO: ['videos', 'mp4', null], TRANSCRIPT: ['transcripts', 'vtt', null] };
  return ({ kind }) => {
    const [folder, ending, format] = folders[kind];
    const storageKey = `${folder}/${++count}.${ending}`;
    return { storageKey, uploadUrl: `https://store.test/${storageKey}?signed`, expiresAt: '2026-12-12T16:00:00Z', format };
  };
}

function authoring(answers = {}, { sendFile, videoDuration = async () => 1499.6 } = {}) {
  const { api, calls } = fakeApi({ prepareUpload: upload, create: { id: 'r-1' }, ...answers });
  const send = sendFile ?? (async (url, file, contentType) => { calls.push(['sendFile', url, file, contentType]); });
  return { authoring: createAuthoring({ api, sendFile: send, videoDuration }), calls };
}

test('FR-027, SRS 9.3: adding a material sends its file to storage, records it with the stored file, and submits it for review', async () => {
  const { authoring: use, calls } = authoring();

  const added = await use.addMaterial(fields, { file: pdf });

  assert.deepEqual(calls, [
    ['prepareUpload', { kind: 'DOCUMENT', contentType: 'application/pdf' }],
    ['sendFile', upload.uploadUrl, pdf, 'application/pdf'],
    ['create', 'materials', { details: details('Optics formula sheet'), accessLevel: 'FREE', materialType: 'FORMULA_SHEET', file: stored }],
    ['submit', 'materials', 'r-1'],
  ]);
  assert.deepEqual(added, { id: 'r-1', title: 'Optics formula sheet' });
});

test('FR-049: a premium material gets its price in shillings before it is submitted', async () => {
  const { authoring: use, calls } = authoring();

  await use.addMaterial({ ...fields, access: 'PREMIUM', price: '3000' }, { file: pdf });

  assert.deepEqual(calls.slice(3), [
    ['setPrice', 'materials', 'r-1', { amount: 3000, currency: 'UGX' }],
    ['submit', 'materials', 'r-1'],
  ]);
  assert.equal(calls[2][2].accessLevel, 'PREMIUM');
});

test('a file the browser gives no type for is known by its ending', async () => {
  const { authoring: use, calls } = authoring({ prepareUpload: { ...upload, format: 'JPEG' } });

  await use.addMaterial(fields, { file: { name: 'ray diagram.JPG', type: '', size: 5 } });

  assert.deepEqual(calls[0], ['prepareUpload', { kind: 'DOCUMENT', contentType: 'image/jpeg' }]);
});

test('nothing is sent until a file is chosen', async () => {
  const { authoring: use, calls } = authoring();

  await assert.rejects(use.addMaterial(fields, { file: null }), /Choose the file to upload/);
  assert.deepEqual(calls, []);
});

test('a file that does not reach storage is not recorded', async () => {
  const { authoring: use, calls } = authoring({}, { sendFile: async () => { throw new Error('The file could not be uploaded (403). Please try again.'); } });

  await assert.rejects(use.addMaterial(fields, { file: pdf }), /could not be uploaded/);
  assert.deepEqual(calls.map(([name]) => name), ['prepareUpload']);
});

test('when a step after recording fails, the message says the draft was kept', async () => {
  const { authoring: use } = authoring({ setPrice: apiError(403, 'Only an administrator may set a price') });

  await assert.rejects(use.addMaterial({ ...fields, access: 'PREMIUM', price: '3000' }, { file: pdf }),
    { message: '“Optics formula sheet” was saved as a draft, but: Only an administrator may set a price' });
});

const lesson = { ...common, title: 'Refraction', topicId: 't-2', access: 'FREE', price: '' };

test('FR-018, FR-012, FR-017: adding a lesson sends its video and transcript, and records the video\'s length in seconds', async () => {
  const measured = [];
  const { authoring: use, calls } = authoring({ prepareUpload: numberedUploads() }, { videoDuration: async file => { measured.push(file); return 1499.6; } });

  const added = await use.addLesson(lesson, { video: mp4, transcript: vtt });

  assert.deepEqual(measured, [mp4]);
  assert.deepEqual(calls, [
    ['prepareUpload', { kind: 'VIDEO', contentType: 'video/mp4' }],
    ['sendFile', 'https://store.test/videos/1.mp4?signed', mp4, 'video/mp4'],
    ['prepareUpload', { kind: 'TRANSCRIPT', contentType: 'text/vtt' }],
    ['sendFile', 'https://store.test/transcripts/2.vtt?signed', vtt, 'text/vtt'],
    ['create', 'lessons', { details: details('Refraction', { topicId: 't-2' }), accessLevel: 'FREE', videoKey: 'videos/1.mp4', durationSeconds: 1500, transcriptKey: 'transcripts/2.vtt' }],
    ['submit', 'lessons', 'r-1'],
  ]);
  assert.deepEqual(added, { id: 'r-1', title: 'Refraction' });
});

test('FR-017: a lesson without a transcript sends only its video', async () => {
  const { authoring: use, calls } = authoring({ prepareUpload: numberedUploads() });

  await use.addLesson({ ...lesson, access: 'PREMIUM', price: '5000' }, { video: mp4, transcript: null });

  assert.deepEqual(calls.map(([name]) => name), ['prepareUpload', 'sendFile', 'create', 'setPrice', 'submit']);
  assert.equal(calls[2][2].transcriptKey, null);
  assert.equal(calls[2][2].accessLevel, 'PREMIUM');
});

test('a lesson needs a video, and one the browser can read; nothing is sent otherwise', async () => {
  const none = authoring();
  await assert.rejects(none.authoring.addLesson(lesson, { video: null, transcript: null }), /Choose the video to upload/);
  assert.deepEqual(none.calls, []);

  const unreadable = authoring({}, { videoDuration: async () => { throw new Error('This video cannot be read. Choose an MP4 file.'); } });
  await assert.rejects(unreadable.authoring.addLesson(lesson, { video: mp4, transcript: null }), /cannot be read/);
  assert.deepEqual(unreadable.calls, []);
});

test('FR-030, FR-037: adding a question paper sends its file and records its type and year; papers are always free', async () => {
  const { authoring: use, calls } = authoring();
  const paper = { ...common, title: 'Physics Paper 1 (2024)', examinationType: 'PAST_PAPER', year: '2024', origin: 'OFFICIAL_EXAMINATION', attribution: 'UNEB', price: '9000' };

  await use.addPaper(paper, { file: pdf });

  assert.deepEqual(calls.slice(2), [
    ['create', 'question-papers', { details: details('Physics Paper 1 (2024)', { origin: 'OFFICIAL_EXAMINATION', attribution: 'UNEB' }), examinationType: 'PAST_PAPER', year: 2024, file: stored }],
    ['submit', 'question-papers', 'r-1'],
  ]);
});

test('FR-033: a paper without a year, such as a practice paper, is recorded without one', async () => {
  const { authoring: use, calls } = authoring();

  await use.addPaper({ ...common, title: 'Practice set', examinationType: 'PRACTICE_PAPER', year: '' }, { file: pdf });

  assert.equal(calls[2][2].year, null);
});

test('FR-039, FR-043, FR-049: adding a guide sends its file and free sample, links the paper it solves, and sets its price', async () => {
  const { authoring: use, calls } = authoring({ prepareUpload: numberedUploads() });
  const guide = { ...common, title: 'Paper 1 worked guide', questionPaperId: 'p-1', price: '15000' };

  await use.addGuide(guide, { file: pdf, preview: sample });

  assert.deepEqual(calls, [
    ['prepareUpload', { kind: 'DOCUMENT', contentType: 'application/pdf' }],
    ['sendFile', 'https://store.test/documents/1.pdf?signed', pdf, 'application/pdf'],
    ['prepareUpload', { kind: 'DOCUMENT', contentType: 'application/pdf' }],
    ['sendFile', 'https://store.test/documents/2.pdf?signed', sample, 'application/pdf'],
    ['create', 'premium-guides', {
      details: details('Paper 1 worked guide'), questionPaperId: 'p-1',
      file: { storageKey: 'documents/1.pdf', format: 'PDF', sizeBytes: 1200 }, preview: { storageKey: 'documents/2.pdf', format: 'PDF', sizeBytes: 300 },
    }],
    ['setPrice', 'premium-guides', 'r-1', { amount: 15000, currency: 'UGX' }],
    ['submit', 'premium-guides', 'r-1'],
  ]);
});

test('a guide may solve no paper and have no sample; its price may come later, from an administrator', async () => {
  const { authoring: use, calls } = authoring();

  await use.addGuide({ ...common, title: 'Revision guide', questionPaperId: '', price: '' }, { file: pdf, preview: null });

  assert.deepEqual(calls.map(([name]) => name), ['prepareUpload', 'sendFile', 'create', 'submit']);
  assert.equal(calls[2][2].questionPaperId, null);
  assert.equal(calls[2][2].preview, null);
});

// ---- Editing (FR-049, FR-051, SRS 14.2, 16.2) ----

const lessonItem = { kind: 'lessons', id: 'l-1', type: 'LESSON', title: 'Refraction', fields: { price: '' } };
const guideItem = { kind: 'premium-guides', id: 'g-1', type: 'PREMIUM_GUIDE', title: 'Paper 1 guide', fields: { price: '15000' } };

test('FR-051: saving an edit sends the corrected details, trimmed', async () => {
  const { authoring: use, calls } = authoring();

  const saved = await use.saveEdits(lessonItem, { ...common, topicId: 't-1', title: ' Refraction of light ' });

  assert.deepEqual(calls, [['updateDetails', 'lessons', 'l-1', details('Refraction of light', { topicId: 't-1' })]]);
  assert.deepEqual(saved, { title: 'Refraction of light', submitted: false });
});

test('FR-049: a guide gets its new price after its details; an unchanged or empty price is not sent again', async () => {
  const changed = authoring();
  await changed.authoring.saveEdits(guideItem, { ...common, title: 'Paper 1 guide', price: '20000' });
  assert.deepEqual(changed.calls.map(([name, , , body]) => [name, body?.amount ?? null]), [['updateDetails', null], ['setPrice', 20000]]);
  assert.deepEqual(changed.calls[1].slice(1), ['premium-guides', 'g-1', { amount: 20000, currency: 'UGX' }]);

  for (const price of ['15000', '']) {
    const same = authoring();
    await same.authoring.saveEdits(guideItem, { ...common, title: 'Paper 1 guide', price });
    assert.deepEqual(same.calls.map(([name]) => name), ['updateDetails'], `price ${JSON.stringify(price)}`);
  }
});

test('SRS 14.2: a draft is submitted for review after it is saved, when asked', async () => {
  const { authoring: use, calls } = authoring();

  const saved = await use.saveEdits(lessonItem, { ...common, topicId: 't-1', title: 'Refraction', then: 'submit' });

  assert.deepEqual(calls.map(([name]) => name), ['updateDetails', 'submit']);
  assert.equal(saved.submitted, true);
});

test('a step that fails after the details are saved says they were saved', async () => {
  const { authoring: use } = authoring({ submit: apiError(409, 'Cannot submit for review: it is not a draft') });

  await assert.rejects(use.saveEdits(lessonItem, { ...common, topicId: 't-1', title: 'Refraction', then: 'submit' }),
    { message: '“Refraction” was saved, but: Cannot submit for review: it is not a draft' });
});
