import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createCurriculumAdmin } from '../../src/curriculum/application/curriculum-admin.js';
import { fakeApi } from '../fakes.js';

const subjects = [{ id: 's-1', name: 'Biology' }, { id: 's-2', name: 'Physics' }];
const topics = {
  's-1': [{ id: 't-1', subjectId: 's-1', name: 'Cells' }],
  's-2': [{ id: 't-2', subjectId: 's-2', name: 'Electricity' }, { id: 't-3', subjectId: 's-2', name: 'Waves' }],
};

test('SRS 5.2: the subjects are the ones the curriculum lists', async () => {
  const { api } = fakeApi({ subjects });

  assert.deepEqual(await createCurriculumAdmin({ api }).subjects(), subjects);
});

test('SRS 5.3: every topic comes with the name of its subject, subject by subject', async () => {
  const { api } = fakeApi({ subjects, topicsOf: id => topics[id] });

  assert.deepEqual(await createCurriculumAdmin({ api }).topics(), [
    { id: 't-1', subjectId: 's-1', name: 'Cells', subjectName: 'Biology' },
    { id: 't-2', subjectId: 's-2', name: 'Electricity', subjectName: 'Physics' },
    { id: 't-3', subjectId: 's-2', name: 'Waves', subjectName: 'Physics' },
  ]);
});

test('FR-027: names are saved without the spaces around them', async () => {
  const { api, calls } = fakeApi();
  const curriculum = createCurriculumAdmin({ api });

  await curriculum.addSubject(' Art ');
  await curriculum.renameSubject('s-1', ' Fine Art ');
  await curriculum.addTopic('s-1', ' Colour ');
  await curriculum.renameTopic('t-1', ' Light ');

  assert.deepEqual(calls, [
    ['createSubject', 'Art'], ['renameSubject', 's-1', 'Fine Art'], ['createTopic', 's-1', 'Colour'], ['renameTopic', 't-1', 'Light'],
  ]);
});
