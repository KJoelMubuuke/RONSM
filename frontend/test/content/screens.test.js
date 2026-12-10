// The content screens: each binder takes the page's elements and the use cases, so it is tested with fakes.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindLessonsCatalogue, bindLessonDetails } from '../../src/content/ui/content-screens.js';
import { el, fakeDocument } from '../dom.js';
import { apiError } from '../fakes.js';

const levels = [{ id: 'l-3', code: 'S3', name: 'Senior 3' }, { id: 'l-4', code: 'S4', name: 'Senior 4' }];
const subjects = [{ id: 's-1', name: 'Biology' }, { id: 's-2', name: 'Physics' }];
const card = (id, changes = {}) => ({
  id, title: `Lesson ${id}`, description: 'About it', subject: 'Physics', level: 'S4', topic: 'Light',
  duration: '42 min', access: 'FREE', price: null, ...changes,
});

/** A catalogue that answers with the given lessons and records every listing it is asked for. */
function fakeCatalogue({ lessons = [card('a')], levelId = 'l-4', lesson = card('a') } = {}) {
  const asked = [];
  const catalogue = {
    choices: async () => ({ levels, subjects, levelId }),
    topicsOf: async subjectId => (subjectId === 's-2' ? [{ id: 't-2', subjectId, name: 'Light' }] : []),
    lessons: async filters => { asked.push(filters); return lessons; },
    lesson: async id => { asked.push(id); if (lesson instanceof Error) throw lesson; return lesson; },
  };
  return { catalogue, asked };
}

function catalogueScreen(catalogue) {
  const select = name => el('select', { name });
  const filters = el('form', {}, select('educationLevelId'), select('subjectId'), select('topicId'),
    el('select', { name: 'access' }, el('option', { value: '' }), el('option', { value: 'FREE' }), el('option', { value: 'PREMIUM' })),
    el('input', { name: 'keyword' }), el('button', { type: 'submit' }));
  const list = el('div', { 'data-list': 'lessons' });
  const document = fakeDocument(filters, list);
  const ready = bindLessonsCatalogue({ filters, list }, { catalogue, document });
  const field = name => filters.querySelector(`[name=${name}]`);
  return { filters, list, ready, field };
}

const options = select => select.querySelectorAll('option').map(option => option.text);
const titles = list => list.querySelectorAll('h3').map(h => h.text);

test('FR-010: the class and subject filters list the curriculum, starting at the class the student chose', async () => {
  const { ready, field } = catalogueScreen(fakeCatalogue().catalogue);
  await ready;

  assert.deepEqual(options(field('educationLevelId')), ['All classes', 'Senior 3 (S3)', 'Senior 4 (S4)']);
  assert.equal(field('educationLevelId').value, 'l-4');
  assert.deepEqual(options(field('subjectId')), ['All subjects', 'Biology', 'Physics']);
  assert.deepEqual(options(field('topicId')), ['All topics']);
});

test('FR-010: the first list is of the lessons for that class', async () => {
  const { catalogue, asked } = fakeCatalogue();
  const { ready } = catalogueScreen(catalogue);
  await ready;

  assert.equal(asked.length, 1);
  assert.equal(asked[0].educationLevelId, 'l-4');
});

test('FR-012: one card per lesson with its subject, class, duration, topic and access, all as text', async () => {
  const { catalogue } = fakeCatalogue({ lessons: [card('a', { title: '<b>Optics</b>' })] });
  const { list, ready } = catalogueScreen(catalogue);
  await ready;

  const [article] = list.querySelectorAll('article');
  assert.equal(article.querySelector('h3').text, '<b>Optics</b>');
  assert.ok(article.text.includes('Physics • S4 • 42 min'));
  assert.ok(article.text.includes('Topic: Light'));
  assert.ok(article.text.includes('FREE'));
  assert.equal(article.querySelector('a').getAttribute('href'), '/content/pages/lesson-details/LessonDetails.html?id=a');
});

test('FR-020: a premium lesson is marked premium, with its price', async () => {
  const { catalogue } = fakeCatalogue({ lessons: [card('p', { access: 'PREMIUM', price: 'UGX 10,000' })] });
  const { list, ready } = catalogueScreen(catalogue);
  await ready;

  const [article] = list.querySelectorAll('article');
  assert.ok(article.text.includes('PREMIUM'));
  assert.ok(article.text.includes('UGX 10,000'));
});

test('FR-011: choosing a subject offers its topics and lists its lessons', async () => {
  const { catalogue, asked } = fakeCatalogue();
  const { ready, field } = catalogueScreen(catalogue);
  await ready;

  field('subjectId').value = 's-2';
  await field('subjectId').fire('change');

  assert.deepEqual(options(field('topicId')), ['All topics', 'Light']);
  assert.equal(asked.at(-1).subjectId, 's-2');
  assert.equal(asked.at(-1).topicId, '');
});

test('FR-011, FR-020: choosing a topic or an access lists the lessons again', async () => {
  const { catalogue, asked } = fakeCatalogue();
  const { ready, field } = catalogueScreen(catalogue);
  await ready;

  field('access').value = 'PREMIUM';
  await field('access').fire('change');
  field('topicId').value = 't-2';
  await field('topicId').fire('change');

  assert.deepEqual(asked.slice(1).map(f => [f.access, f.topicId]), [['PREMIUM', ''], ['PREMIUM', 't-2']]);
});

test('SRS 8.2: searching by keyword lists the lessons again, without reloading the page', async () => {
  const { catalogue, asked } = fakeCatalogue();
  const { filters, ready, field } = catalogueScreen(catalogue);
  await ready;

  field('keyword').value = 'prism';
  const event = await filters.fire('submit');

  assert.ok(event.defaultPrevented);
  assert.equal(asked.at(-1).keyword, 'prism');
});

test('FR-010: when no lesson matches, the list says so', async () => {
  const { list, ready } = catalogueScreen(fakeCatalogue({ lessons: [] }).catalogue);
  await ready;

  assert.deepEqual(titles(list), []);
  assert.equal(list.text, 'No lesson matches these filters yet.');
});

/** As on the page: the breadcrumb is above the lesson's panel, not in it. */
function lessonScreen(catalogue, id = 'a') {
  const slot = name => el('span', { 'data-lesson': name });
  const breadcrumb = el('nav', {}, el('a', {}, 'Lessons'), slot('crumb'));
  const view = el('div', { 'data-view': 'lesson' }, slot('meta'), slot('access'), slot('duration'),
    el('h1', { 'data-lesson': 'title' }), el('p', { 'data-lesson': 'description' }), slot('topic'), slot('price'));
  const document = fakeDocument(breadcrumb, view);
  const ready = bindLessonDetails(view, { catalogue, id, document });
  const shown = name => document.querySelector(`[data-lesson=${name}]`);
  return { view, ready, shown };
}

test('FR-012: the lesson page shows its title, description, subject, class, topic, duration and access', async () => {
  const { catalogue, asked } = fakeCatalogue({ lesson: card('a', { title: 'Refraction' }) });
  const { ready, shown } = lessonScreen(catalogue);
  await ready;

  assert.deepEqual(asked, ['a']);
  assert.equal(shown('title').text, 'Refraction');
  assert.equal(shown('crumb').text, 'Refraction');
  assert.equal(shown('description').text, 'About it');
  assert.equal(shown('meta').text, 'Physics • S4');
  assert.equal(shown('topic').text, 'Topic: Light');
  assert.equal(shown('duration').text, '42 min');
  assert.equal(shown('access').text, 'FREE');
  assert.ok(shown('price').hidden);
});

test('FR-020: a premium lesson page shows the price', async () => {
  const { catalogue } = fakeCatalogue({ lesson: card('a', { access: 'PREMIUM', price: 'UGX 10,000' }) });
  const { ready, shown } = lessonScreen(catalogue);
  await ready;

  assert.equal(shown('access').text, 'PREMIUM');
  assert.equal(shown('price').text, 'Price: UGX 10,000');
  assert.equal(shown('price').hidden, false);
});

test('a lesson that cannot be found says so, instead of an empty page', async () => {
  const { catalogue } = fakeCatalogue({ lesson: apiError(404, 'No lesson') });
  const { view, ready } = lessonScreen(catalogue);
  await ready;

  assert.equal(view.text, 'This lesson is not available. It may have been removed, or the link is incomplete.');
});

test('a link without a lesson id says the same, without asking the API', async () => {
  const { catalogue, asked } = fakeCatalogue();
  const { view, ready } = lessonScreen(catalogue, null);
  await ready;

  assert.deepEqual(asked, []);
  assert.equal(view.text, 'This lesson is not available. It may have been removed, or the link is incomplete.');
});
