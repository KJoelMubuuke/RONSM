import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createDescriber, progressOf } from '../../src/learning/application/resources.js';
import { fakeApi } from '../fakes.js';
import { curriculum, guide, lesson, line, material, paper } from './fixtures.js';

test('a lesson is described by its subject, class, topic and length (FR-012)', async () => {
  const { api } = fakeApi(curriculum);

  const described = await createDescriber({ api })(lesson());

  assert.deepEqual(described, {
    type: 'LESSON', kind: 'lessons', id: 'les-1', noun: 'Lesson', title: 'Solving quadratic equations',
    description: 'Roots from graphs', subject: 'Mathematics', level: 'S4', topic: 'Quadratic Equations',
    place: 'Mathematics • S4', duration: '42 min', durationSeconds: 2520, access: 'FREE', price: null,
    downloadable: false, status: 'PUBLISHED', questionPaperId: null,
  });
});

test('each kind has its address part and noun, and a premium resource its price', async () => {
  const describe = createDescriber({ api: fakeApi(curriculum).api });

  const [aPaper, aMaterial, aGuide] = await Promise.all([describe(paper()), describe(material()), describe(guide())]);

  assert.deepEqual([aPaper.kind, aPaper.noun, aPaper.downloadable], ['question-papers', 'Question Paper', true]);
  assert.deepEqual([aMaterial.kind, aMaterial.noun], ['materials', 'Material']);
  assert.deepEqual([aGuide.kind, aGuide.noun, aGuide.price, aGuide.questionPaperId], ['premium-guides', 'Guide', 'UGX 15,000', 'pap-1']);
  assert.equal(aGuide.duration, '');
});

test('the curriculum is read once however many resources are described', async () => {
  const { api, calls } = fakeApi(curriculum);
  const describe = createDescriber({ api });

  await Promise.all([describe(lesson()), describe(lesson({ id: 'les-2' })), describe(paper())]);

  assert.deepEqual(calls.map(([method]) => method).sort(), ['levels', 'subjects', 'topicsOf']);
});

test('a name the curriculum no longer has is left out of the place', async () => {
  const describe = createDescriber({ api: fakeApi(curriculum).api });

  const described = await describe(lesson({ subjectId: 'gone', topicId: null }));

  assert.equal(described.place, 'S4');
  assert.equal(described.topic, '');
});

test('how far a lesson got: not started, a share of its length, or completed (FR-014, FR-061)', () => {
  assert.deepEqual(progressOf(2520, undefined), { percent: 0, label: 'Not started', completed: false, resumeAt: 0 });
  assert.deepEqual(progressOf(2520, line(lesson(), { resumeAtSeconds: 860 })),
    { percent: 34, label: '34%', completed: false, resumeAt: 860 });
  assert.deepEqual(progressOf(2520, line(lesson(), { resumeAtSeconds: 860, completed: true })),
    { percent: 100, label: 'Completed', completed: true, resumeAt: 860 });
  assert.deepEqual(progressOf(null, line(lesson(), { resumeAtSeconds: 60 })),
    { percent: 0, label: 'Started', completed: false, resumeAt: 60 });
});
