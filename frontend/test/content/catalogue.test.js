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

/** A page as the API answers it, holding every resource found. */
const pageOf = (items, changes = {}) => ({ items, total: items.length, page: 1, size: 20, ...changes });

/** `search` gives what the API finds, both for a whole search and for a page of it. */
function catalogueWith(answers = {}) {
  const { search = [lesson('a')] } = answers;
  const { api, calls } = fakeApi({
    levels, subjects, topicsOf: id => topics[id], profile: { educationLevelId: 'l-4' }, search, page: query => pageOf(typeof search === 'function' ? search(query) : search), ...answers,
  });
  return { catalogue: createCatalogue({ api }), calls };
}

test('FR-010, FR-011: lessons are searched by the chosen class, subject, topic and keyword', async () => {
  const { catalogue, calls } = catalogueWith();

  await catalogue.lessons({ educationLevelId: 'l-4', subjectId: 's-2', topicId: 't-2', access: 'FREE', keyword: 'prism' });

  assert.deepEqual(calls.filter(([method]) => method === 'page'),
    [['page', { type: 'LESSON', educationLevelId: 'l-4', subjectId: 's-2', topicId: 't-2', keyword: 'prism', accessLevel: 'FREE', page: 1 }]]);
});

test('FR-012: each lesson shows its subject, class, topic, duration and whether it is free', async () => {
  const { catalogue } = catalogueWith();

  assert.deepEqual((await catalogue.lessons({})).items, [{
    id: 'a', title: 'Lesson a', description: 'About it', subject: 'Physics', level: 'S4', topic: 'Light',
    duration: '42 min', access: 'FREE', price: null, educationLevelId: 'l-4', subjectId: 's-2', topicId: 't-2',
  }]);
});

test('FR-012: durations are in whole minutes, and a short lesson is never "0 min"', async () => {
  const { catalogue } = catalogueWith({ search: [lesson('a', { durationSeconds: 29 }), lesson('b', { durationSeconds: 90 })] });

  assert.deepEqual((await catalogue.lessons({})).items.map(l => l.duration), ['1 min', '2 min']);
});

test('FR-020: a premium lesson shows its price', async () => {
  const { catalogue } = catalogueWith({ search: [lesson('a', { accessLevel: 'PREMIUM', price: { amount: 10000.0, currency: 'UGX' } })] });

  const { items: [premium] } = await catalogue.lessons({});

  assert.equal(premium.access, 'PREMIUM');
  assert.equal(premium.price, 'UGX 10,000');
});

test('NFR-002: a list comes a page at a time, with how many there are and whether more follow', async () => {
  const { catalogue, calls } = catalogueWith({ page: ({ page }) => pageOf([lesson(`on-${page}`)], { total: 41, page }) });

  const second = await catalogue.lessons({}, 2);
  const third = await catalogue.lessons({}, 3);

  assert.deepEqual([second.items[0].id, second.total, second.more], ['on-2', 41, true]);
  assert.deepEqual([third.items[0].id, third.total, third.more], ['on-3', 41, false]);
  assert.deepEqual(calls.filter(([method]) => method === 'page').map(([, query]) => query.page), [2, 3]);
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

  assert.deepEqual(calls.filter(([method]) => method !== 'page').map(([method]) => method).sort(),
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

const material = (id, changes = {}) => ({
  type: 'ACADEMIC_MATERIAL', id, title: `Material ${id}`, description: 'Notes', status: 'PUBLISHED',
  educationLevelId: 'l-4', subjectId: 's-2', topicId: null, accessLevel: 'FREE', price: null,
  materialType: 'FORMULA_SHEET', updatedAt: '2026-11-12T08:30:00Z', downloadable: true, ...changes,
});
const paper = (id, changes = {}) => ({
  type: 'QUESTION_PAPER', id, title: `Paper ${id}`, description: null, status: 'PUBLISHED',
  educationLevelId: 'l-4', subjectId: 's-2', topicId: null, accessLevel: 'FREE', price: null,
  examinationType: 'PAST_PAPER', year: 2024, source: 'UNEB', downloadable: true, ...changes,
});
const guide = (id, changes = {}) => ({
  type: 'PREMIUM_GUIDE', id, title: `Guide ${id}`, description: 'Worked solutions', status: 'PUBLISHED',
  educationLevelId: 'l-4', subjectId: 's-2', topicId: null, accessLevel: 'PREMIUM', price: { amount: 15000, currency: 'UGX' },
  questionPaperId: 'p-1', previewAvailable: true, ...changes,
});
/** The search answers by the type asked for, as the API does. */
const byType = lists => query => lists[query.type] ?? [];

test('FR-021: materials are searched by the chosen class, subject, topic and keyword', async () => {
  const { catalogue, calls } = catalogueWith({ search: [] });

  await catalogue.materials({ educationLevelId: 'l-4', subjectId: 's-2', topicId: 't-2', keyword: 'waves', materialType: 'NOTES', access: 'FREE' });

  assert.deepEqual(calls.filter(([method]) => method === 'page'),
    [['page', { type: 'ACADEMIC_MATERIAL', educationLevelId: 'l-4', subjectId: 's-2', topicId: 't-2', keyword: 'waves', accessLevel: 'FREE', materialType: 'NOTES', page: 1 }]]);
});

test('FR-028, FR-029: each material shows its kind, whether it is free, and when it was last updated', async () => {
  const { catalogue } = catalogueWith({ search: [material('m')] });

  assert.deepEqual((await catalogue.materials({})).items, [{
    id: 'm', title: 'Material m', description: 'Notes', subject: 'Physics', level: 'S4', topic: '', access: 'FREE',
    price: null, educationLevelId: 'l-4', subjectId: 's-2', topicId: null, materialType: 'Formula sheet', updated: '12 Nov 2026',
    downloadable: true,
  }]);
});

test('FR-031 to FR-033, FR-040, SRS 8.3: papers are searched by class, subject, topic, year, examination type and keyword', async () => {
  const { catalogue, calls } = catalogueWith({ search: [] });

  await catalogue.papers({ educationLevelId: 'l-4', subjectId: 's-2', topicId: '', year: '2023', examinationType: 'PAST_PAPER', keyword: 'paper 1' });

  assert.deepEqual(calls.filter(([method]) => method === 'page'),
    [['page', { type: 'QUESTION_PAPER', educationLevelId: 'l-4', subjectId: 's-2', topicId: '', year: '2023', examinationType: 'PAST_PAPER', keyword: 'paper 1', page: 1 }]]);
  assert.ok(!calls.some(([method]) => method === 'search'), 'no paper found, so no guide is looked for');
});

test('FR-036, FR-039: each paper shows its subject, class, year, examination type, source and the guides that solve it', async () => {
  const { catalogue, calls } = catalogueWith({ search: byType({ QUESTION_PAPER: [paper('p-1'), paper('p-2')], PREMIUM_GUIDE: [guide('g-1'), guide('g-9', { questionPaperId: 'p-9' })] }) });

  const { items: [first, second] } = await catalogue.papers({});

  assert.deepEqual(first, {
    id: 'p-1', title: 'Paper p-1', description: null, subject: 'Physics', level: 'S4', topic: '', access: 'FREE', price: null,
    educationLevelId: 'l-4', subjectId: 's-2', topicId: null, examinationType: 'Past paper', year: 2024, source: 'UNEB',
    downloadable: true, guides: [{ id: 'g-1', title: 'Guide g-1' }],
  });
  assert.deepEqual(second.guides, []);
  assert.deepEqual(calls.filter(([method]) => method === 'search'), [['search', { type: 'PREMIUM_GUIDE', questionPaperId: ['p-1', 'p-2'] }]]);
});

test('FR-033: the years to choose from are those of the published papers, as the API gives them', async () => {
  const { catalogue } = catalogueWith({ paperYears: [2024, 2022] });

  assert.deepEqual(await catalogue.paperYears(), [2024, 2022]);
});

test('FR-039: every paper of a class and subject can be chosen when linking a guide', async () => {
  const { catalogue, calls } = catalogueWith({ search: [paper('p-1')] });

  assert.deepEqual((await catalogue.papersToLink({ educationLevelId: 'l-4', subjectId: 's-2' })).map(item => [item.id, item.title]), [['p-1', 'Paper p-1']]);
  assert.deepEqual(calls.filter(([method]) => method === 'search'), [['search', { type: 'QUESTION_PAPER', educationLevelId: 'l-4', subjectId: 's-2' }]]);
});

test('FR-036, FR-039: one paper, by its id, with the guides that solve it', async () => {
  const { catalogue, calls } = catalogueWith({ describe: paper('p-1'), guidesFor: [guide('g-1')] });

  const found = await catalogue.paper('p-1');

  assert.deepEqual(calls.filter(([method]) => method === 'describe' || method === 'guidesFor'),
    [['describe', 'question-papers', 'p-1'], ['guidesFor', 'p-1']]);
  assert.equal(found.examinationType, 'Past paper');
  assert.deepEqual(found.guides, [{ id: 'g-1', title: 'Guide g-1' }]);
});

test('FR-041, FR-042: guides are searched by class, subject and keyword, each with its title, subject, class and price', async () => {
  const { catalogue, calls } = catalogueWith({ search: [guide('g-1')] });

  const { items: guides } = await catalogue.guides({ educationLevelId: 'l-4', subjectId: 's-2', keyword: 'paper' });

  assert.deepEqual(calls.filter(([method]) => method === 'page'),
    [['page', { type: 'PREMIUM_GUIDE', educationLevelId: 'l-4', subjectId: 's-2', keyword: 'paper', page: 1 }]]);
  assert.deepEqual(guides, [{
    id: 'g-1', title: 'Guide g-1', description: 'Worked solutions', subject: 'Physics', level: 'S4', topic: '',
    access: 'PREMIUM', price: 'UGX 15,000', educationLevelId: 'l-4', subjectId: 's-2', topicId: null, questionPaperId: 'p-1',
    previewAvailable: true,
  }]);
});

test('FR-022, FR-042: one material or one guide, by its id', async () => {
  const { catalogue, calls } = catalogueWith({ describe: (kind, id) => (kind === 'materials' ? material(id) : guide(id)) });

  assert.equal((await catalogue.material('m')).materialType, 'Formula sheet');
  assert.equal((await catalogue.guide('g')).price, 'UGX 15,000');
  assert.deepEqual(calls.filter(([method]) => method === 'describe'), [['describe', 'materials', 'm'], ['describe', 'premium-guides', 'g']]);
});

test('SRS 6.10: describe names the class, subject and topic of any resource, whatever its status', async () => {
  const { catalogue } = catalogueWith();

  const described = await catalogue.describe(lesson('d', { status: 'SUBMITTED_FOR_REVIEW' }));

  assert.equal(described.title, 'Lesson d');
  assert.equal(described.subject, 'Physics');
  assert.equal(described.level, 'S4');
  assert.equal(described.topic, 'Light');
  assert.equal(described.duration, '42 min');
});

test('FR-025, SRS 13.1, 13.3: the downloadable materials are those that may be downloaded, each with its file size', async () => {
  const material = (id, changes) => ({ ...lesson(id), type: 'ACADEMIC_MATERIAL', materialType: 'NOTES', durationSeconds: null, ...changes });
  const { catalogue, calls } = catalogueWith({
    search: [material('m-1', { downloadable: true, sizeBytes: 2516582 }), material('m-2', { downloadable: false })],
  });

  const { items: found } = await catalogue.downloadable();

  assert.deepEqual(found.map(item => [item.id, item.size, item.subject, item.level]), [['m-1', '2.4 MB', 'Physics', 'S4']]);
  assert.deepEqual(calls.filter(([method]) => method === 'page'), [['page', { type: 'ACADEMIC_MATERIAL', page: 1 }]]);
});
