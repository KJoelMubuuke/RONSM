import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createSaving } from '../../src/content/application/saving.js';
import { fakeApi } from '../fakes.js';

const saved = [{ type: 'ACADEMIC_MATERIAL', id: 'mat-1' }, { type: 'LESSON', id: 'pap-1' }];

test('a resource is saved when the saved list holds it, of the same kind (FR-016, FR-026, FR-063)', async () => {
  const saving = createSaving({ api: fakeApi({ saved }).api });

  assert.equal(await saving.isSaved('materials', 'mat-1'), true);
  assert.equal(await saving.isSaved('question-papers', 'pap-1'), false);
});

test('saving and unsaving go to the API and say the new state', async () => {
  const { api, calls } = fakeApi();
  const saving = createSaving({ api });

  assert.equal(await saving.toggle('materials', 'mat-1', false), true);
  assert.equal(await saving.toggle('materials', 'mat-1', true), false);

  assert.deepEqual(calls, [['save', 'materials', 'mat-1'], ['unsave', 'materials', 'mat-1']]);
});
