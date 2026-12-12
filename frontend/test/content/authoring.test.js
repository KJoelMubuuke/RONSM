// Use cases: adding content (FR-018, FR-027, FR-037, SRS 14.2). The file goes from the browser straight to storage
// through a signed link (SRS 9.3, A-37); the API then records the resource, which starts as a draft.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createAuthoring } from '../../src/content/application/authoring.js';
import { apiError, fakeApi } from '../fakes.js';

const pdf = { name: 'Sheet.PDF', type: 'application/pdf', size: 1200 };
const fields = {
  title: ' Optics formula sheet ', description: 'All of optics', materialType: 'FORMULA_SHEET', educationLevelId: 'l-4', subjectId: 's-2',
  topicId: '', access: 'FREE', price: '', origin: 'ORIGINAL', attribution: 'RONSM',
};
const upload = { storageKey: 'documents/u.pdf', uploadUrl: 'https://store.test/documents/u.pdf?signed', expiresAt: '2026-12-12T16:00:00Z', format: 'PDF' };

function authoring(answers = {}, sendFile) {
  const { api, calls } = fakeApi({ prepareUpload: upload, create: { id: 'm-1' }, ...answers });
  const send = sendFile ?? (async (url, file, contentType) => { calls.push(['sendFile', url, file, contentType]); });
  return { authoring: createAuthoring({ api, sendFile: send }), calls };
}

test('FR-027, SRS 9.3: adding a material sends its file to storage, records it with the stored file, and submits it for review', async () => {
  const { authoring: use, calls } = authoring();

  const added = await use.addMaterial(fields, pdf);

  assert.deepEqual(calls, [
    ['prepareUpload', { kind: 'DOCUMENT', contentType: 'application/pdf' }],
    ['sendFile', upload.uploadUrl, pdf, 'application/pdf'],
    ['create', 'materials', {
      details: { title: 'Optics formula sheet', description: 'All of optics', educationLevelId: 'l-4', subjectId: 's-2', topicId: null, origin: 'ORIGINAL', attribution: 'RONSM' },
      accessLevel: 'FREE', materialType: 'FORMULA_SHEET', file: { storageKey: 'documents/u.pdf', format: 'PDF', sizeBytes: 1200 },
    }],
    ['submit', 'materials', 'm-1'],
  ]);
  assert.deepEqual(added, { id: 'm-1', title: 'Optics formula sheet' });
});

test('FR-049: a premium material gets its price in shillings before it is submitted', async () => {
  const { authoring: use, calls } = authoring();

  await use.addMaterial({ ...fields, access: 'PREMIUM', price: '3000' }, pdf);

  assert.deepEqual(calls.slice(3).map(([name, ...rest]) => [name, ...rest]), [
    ['setPrice', 'materials', 'm-1', { amount: 3000, currency: 'UGX' }],
    ['submit', 'materials', 'm-1'],
  ]);
  assert.equal(calls[2][2].accessLevel, 'PREMIUM');
});

test('a file the browser gives no type for is known by its ending', async () => {
  const { authoring: use, calls } = authoring({ prepareUpload: { ...upload, format: 'JPEG' } });

  await use.addMaterial(fields, { name: 'ray diagram.JPG', type: '', size: 5 });

  assert.deepEqual(calls[0], ['prepareUpload', { kind: 'DOCUMENT', contentType: 'image/jpeg' }]);
});

test('nothing is sent until a file is chosen', async () => {
  const { authoring: use, calls } = authoring();

  await assert.rejects(use.addMaterial(fields, null), /Choose the file to upload/);
  assert.deepEqual(calls, []);
});

test('a file that does not reach storage is not recorded', async () => {
  const { authoring: use, calls } = authoring({}, async () => { throw new Error('The file could not be uploaded (403). Please try again.'); });

  await assert.rejects(use.addMaterial(fields, pdf), /could not be uploaded/);
  assert.deepEqual(calls.map(([name]) => name), ['prepareUpload']);
});

test('when a step after recording fails, the message says the draft was kept', async () => {
  const { authoring: use } = authoring({ setPrice: apiError(403, 'Only an administrator may set a price') });

  await assert.rejects(use.addMaterial({ ...fields, access: 'PREMIUM', price: '3000' }, pdf),
    { message: '“Optics formula sheet” was saved as a draft, but: Only an administrator may set a price' });
});
