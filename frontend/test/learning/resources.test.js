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
    downloadable: false, status: 'PUBLISHED', questionPaperId: null, examination: '', year: null, materialType: '', transcript: false,
    detail: '42 min',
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

test('a paper says its examination type and year, and a material its kind (FR-022, FR-036)', async () => {
  const describe = createDescriber({ api: fakeApi(curriculum).api });

  const [aPaper, aMaterial, aLesson] = await Promise.all([
    describe(paper({ examinationType: 'PRACTICE_PAPER' })), describe(material()), describe(lesson())]);

  assert.deepEqual([aPaper.examination, aPaper.year, aPaper.detail], ['Practice paper', 2023, 'Practice paper • 2023']);
  assert.deepEqual([aMaterial.materialType, aMaterial.detail], ['Formula sheet', 'Formula sheet']);
  assert.equal(aLesson.detail, '42 min');
});

test('FR-017: a lesson says whether it has a transcript', async () => {
  const describe = createDescriber({ api: fakeApi(curriculum).api });

  assert.deepEqual([(await describe(lesson({ transcriptAvailable: true }))).transcript, (await describe(lesson())).transcript], [true, false]);
});
