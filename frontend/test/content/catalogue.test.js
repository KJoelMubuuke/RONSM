import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createCatalogue } from '../../src/content/application/catalogue.js';
import { fakeApi } from '../fakes.js';

const levels = [{ id: 'l-3', code: 'S3', name: 'Senior 3', stage: 'O_LEVEL' }, { id: 'l-4', code: 'S4', name: 'Senior 4', stage: 'O_LEVEL' }];
const subjects = [{ id: 's-1', name: 'Biology' }, { id: 's-2', name: 'Physics' }];
const topics = { 's-1': [{ id: 't-1', subjectId: 's-1', name: 'Cells' }], 's-2': [{ id: 't-2', subjectId: 's-2', name: 'Light' }] };

const lesson = (id, changes = {}) => ({
  type: 'LESSON', id, title: `Lesson ${id}`, description: 'About it', status: 'PUBLISHED',
  educationLevelId: 'l-4', subjectId: 's-2', topicId: 't-2', accessLevel: 'FREE', price: null,
  durationSeconds: 2520, ...changes,
});

function catalogueWith(answers = {}) {
  const { api, calls } = fakeApi({
    levels, subjects, topicsOf: id => topics[id], profile: { educationLevelId: 'l-4' }, search: [lesson('a')], ...answers,
  });
  return { catalogue: createCatalogue({ api }), calls };
}

test('FR-010, FR-011: lessons are searched by the chosen class, subject, topic and keyword', async () => {
  const { catalogue, calls } = catalogueWith();

  await catalogue.lessons({ educationLevelId: 'l-4', subjectId: 's-2', topicId: 't-2', access: 'FREE', keyword: 'prism' });

  assert.deepEqual(calls.filter(([method]) => method === 'search'),
    [['search', { type: 'LESSON', educationLevelId: 'l-4', subjectId: 's-2', topicId: 't-2', keyword: 'prism' }]]);
});

test('FR-012: each lesson shows its subject, class, topic, duration and whether it is free', async () => {
  const { catalogue } = catalogueWith();

  assert.deepEqual(await catalogue.lessons({}), [{
    id: 'a', title: 'Lesson a', description: 'About it', subject: 'Physics', level: 'S4', topic: 'Light',
    duration: '42 min', access: 'FREE', price: null, educationLevelId: 'l-4', subjectId: 's-2', topicId: 't-2',
  }]);
});

test('FR-012: durations are in whole minutes, and a short lesson is never "0 min"', async () => {
  const { catalogue } = catalogueWith({ search: [lesson('a', { durationSeconds: 29 }), lesson('b', { durationSeconds: 90 })] });

  assert.deepEqual((await catalogue.lessons({})).map(l => l.duration), ['1 min', '2 min']);
});

test('FR-020: a premium lesson shows its price', async () => {
  const { catalogue } = catalogueWith({ search: [lesson('a', { accessLevel: 'PREMIUM', price: { amount: 10000.0, currency: 'UGX' } })] });

  const [premium] = await catalogue.lessons({});

  assert.equal(premium.access, 'PREMIUM');
  assert.equal(premium.price, 'UGX 10,000');
});

test('FR-020: the access choice keeps only the free or only the premium lessons', async () => {
  const both = [lesson('free'), lesson('paid', { accessLevel: 'PREMIUM', price: { amount: 5000, currency: 'UGX' } })];
  const { catalogue } = catalogueWith({ search: both });

  assert.deepEqual((await catalogue.lessons({ access: 'FREE' })).map(l => l.id), ['free']);
  assert.deepEqual((await catalogue.lessons({ access: 'PREMIUM' })).map(l => l.id), ['paid']);
  assert.deepEqual((await catalogue.lessons({ access: '' })).map(l => l.id), ['free', 'paid']);
});

test('FR-010: the filters offer the curriculum, starting at the class the student chose (FR-005)', async () => {
  const { catalogue } = catalogueWith();

  assert.deepEqual(await catalogue.choices(), { levels, subjects, levelId: 'l-4' });
});

test('FR-010: someone who has not chosen a class starts with every class', async () => {
  const { catalogue } = catalogueWith({ profile: { educationLevelId: null } });

  assert.equal((await catalogue.choices()).levelId, '');
});

test('FR-011: the topics are those of the chosen subject; with no subject there is none to choose', async () => {
  const { catalogue, calls } = catalogueWith();

  assert.deepEqual(await catalogue.topicsOf('s-1'), topics['s-1']);
  assert.deepEqual(await catalogue.topicsOf(''), []);
  assert.deepEqual(calls.filter(([method]) => method === 'topicsOf'), [['topicsOf', 's-1']]);
});

test('FR-012: one lesson, by its id, with the same details', async () => {
  const { catalogue, calls } = catalogueWith({ describe: lesson('a', { topicId: 't-2' }) });

  const found = await catalogue.lesson('a');

  assert.deepEqual(calls.filter(([method]) => method === 'describe'), [['describe', 'lessons', 'a']]);
  assert.equal(found.title, 'Lesson a');
  assert.equal(found.topic, 'Light');
});

test('the names of the curriculum are fetched once, however often lessons are listed', async () => {
  const { catalogue, calls } = catalogueWith();

  await catalogue.lessons({});
  await catalogue.lessons({ subjectId: 's-2' });

  assert.deepEqual(calls.filter(([method]) => method !== 'search').map(([method]) => method).sort(),
    ['levels', 'subjects', 'topicsOf']);
});

test('FR-010: a subject page names its subject and class, and offers the subject\'s topics', async () => {
  const { catalogue } = catalogueWith();

  assert.deepEqual(await catalogue.place({ educationLevelId: 'l-3', subjectId: 's-2' }),
    { level: levels[0], subject: subjects[1], topic: null, topics: topics['s-2'] });
});

test('FR-010, FR-005: a subject page whose link names no class is for the class the student chose', async () => {
  const { catalogue } = catalogueWith();

  assert.equal((await catalogue.place({ subjectId: 's-2' })).level, levels[1]);
});

test('FR-010: a student who has chosen no class sees the subject for every class', async () => {
  const { catalogue } = catalogueWith({ profile: { educationLevelId: null } });

  assert.equal((await catalogue.place({ subjectId: 's-2' })).level, null);
});

test('FR-011: a topic page names its topic', async () => {
  const { catalogue } = catalogueWith();

  assert.deepEqual((await catalogue.place({ subjectId: 's-2', topicId: 't-2' })).topic, topics['s-2'][0]);
});

test('a subject or topic that is not in the curriculum is named as missing', async () => {
  const { catalogue } = catalogueWith({ topicsOf: () => [] });

  const place = await catalogue.place({ subjectId: 'gone', topicId: 'gone' });

  assert.equal(place.subject, null);
  assert.equal(place.topic, null);
});
