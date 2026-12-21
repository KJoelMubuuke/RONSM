// The lesson screens: each binder takes the page's elements and the use cases, so it is tested with fakes.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindLessonsCatalogue, bindLessonDetails, bindSubjectLessons, bindTopicLessons } from '../../src/content/ui/lesson-screens.js';
import { el, fakeDocument } from '../dom.js';
import { apiError } from '../fakes.js';

const levels = [{ id: 'l-3', code: 'S3', name: 'Senior 3' }, { id: 'l-4', code: 'S4', name: 'Senior 4' }];
const subjects = [{ id: 's-1', name: 'Biology' }, { id: 's-2', name: 'Physics' }];
const card = (id, changes = {}) => ({
  id, title: `Lesson ${id}`, description: 'About it', subject: 'Physics', level: 'S4', topic: 'Light',
  duration: '42 min', access: 'FREE', price: null, educationLevelId: 'l-4', subjectId: 's-2', topicId: 't-2', ...changes,
});
const light = { id: 't-2', subjectId: 's-2', name: 'Light' };
const physicsInS4 = { level: levels[1], subject: subjects[1], topic: null, topics: [light] };

/** A catalogue that answers with the given lessons and records every listing it is asked for. */
function fakeCatalogue({ lessons = [card('a')], levelId = 'l-4', lesson = card('a'), place = physicsInS4 } = {}) {
  const asked = [];
  const placed = [];
  const catalogue = {
    choices: async () => ({ levels, subjects, levelId }),
    topicsOf: async subjectId => (subjectId === 's-2' ? [{ id: 't-2', subjectId, name: 'Light' }] : []),
    lessons: async (filters, page) => {
      asked.push(filters);
      return typeof lessons === 'function' ? lessons(filters, page) : { items: lessons, total: lessons.length, more: false };
    },
    lesson: async id => { asked.push(id); if (lesson instanceof Error) throw lesson; return lesson; },
    place: async query => { placed.push(query); if (place instanceof Error) throw place; return place; },
  };
  return { catalogue, asked, placed };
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
  const view = el('div', { 'data-view': 'lesson' }, el('a', { 'data-lesson': 'meta' }), slot('access'), slot('duration'),
    el('h1', { 'data-lesson': 'title' }), el('a', { 'data-lesson': 'topic' }), el('p', { 'data-lesson': 'description' }), slot('price'),
    el('span', { 'data-part': 'buy', hidden: '' }, el('a', { 'data-lesson': 'buy' })));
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

test('FR-044, SRS 12.1: a premium lesson page leads to buying it; a free one does not', async () => {
  const premium = lessonScreen(fakeCatalogue({ lesson: card('a', { access: 'PREMIUM', price: 'UGX 10,000' }) }).catalogue);
  const free = lessonScreen(fakeCatalogue({ lesson: card('a') }).catalogue);
  await Promise.all([premium.ready, free.ready]);

  assert.equal(premium.view.querySelector('[data-part=buy]').hidden, false);
  assert.equal(premium.shown('buy').getAttribute('href'), '/commerce/pages/purchase-confirmation/PurchaseConfirmation.html?kind=lessons&id=a');
  assert.ok(free.view.querySelector('[data-part=buy]').hidden);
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

test('FR-010, FR-011: the lesson page leads to more lessons in its subject and on its topic', async () => {
  const { ready, shown } = lessonScreen(fakeCatalogue().catalogue);
  await ready;

  assert.equal(shown('meta').getAttribute('href'), '/content/pages/subject-lessons/SubjectLessons.html?subjectId=s-2&educationLevelId=l-4');
  assert.equal(shown('topic').getAttribute('href'), '/content/pages/topic-lessons/TopicLessons.html?subjectId=s-2&topicId=t-2&educationLevelId=l-4');
  assert.equal(shown('topic').hidden, false);
});

test('FR-011: a lesson filed under no topic shows no topic link', async () => {
  const { catalogue } = fakeCatalogue({ lesson: card('a', { topic: '', topicId: null }) });
  const { ready, shown } = lessonScreen(catalogue);
  await ready;

  assert.ok(shown('topic').hidden);
});

/** As on the page: the breadcrumb is above the panel; the topics are offered under a heading of their own. */
function placeScreen(bind, catalogue, query) {
  const slot = name => el('span', { 'data-place': name });
  const breadcrumb = el('nav', {}, el('a', {}, 'Lessons'), el('a', { 'data-place': 'subject' }), slot('crumb'));
  const view = el('div', { 'data-view': 'place' }, slot('badge'), el('h1', { 'data-place': 'title' }), slot('summary'),
    el('div', { 'data-part': 'topics', hidden: '' }, el('h2', {}, 'Topics'), el('div', { 'data-list': 'topics' })),
    el('div', { 'data-list': 'lessons' }));
  const document = fakeDocument(breadcrumb, view);
  const ready = bind(view, { catalogue, query, document });
  const shown = name => document.querySelector(`[data-place=${name}]`);
  return { view, ready, shown, list: view.querySelector('[data-list=lessons]'), document };
}

test('FR-010: the subject page names the subject and class, and lists its lessons for that class', async () => {
  const { catalogue, asked, placed } = fakeCatalogue({ lessons: [card('a', { title: 'Refraction' })] });
  const { ready, shown, list } = placeScreen(bindSubjectLessons, catalogue, { subjectId: 's-2', educationLevelId: 'l-4' });
  await ready;

  assert.deepEqual(placed, [{ subjectId: 's-2', educationLevelId: 'l-4' }]);
  assert.deepEqual(asked, [{ educationLevelId: 'l-4', subjectId: 's-2' }]);
  assert.equal(shown('crumb').text, 'Physics (S4)');
  assert.equal(shown('title').text, 'S4 Physics Lessons');
  assert.equal(shown('summary').text, '1 recorded lesson');
  assert.deepEqual(titles(list), ['Refraction']);
});

test('FR-011: the subject page leads to each of its topics', async () => {
  const { view, ready } = placeScreen(bindSubjectLessons, fakeCatalogue().catalogue, { subjectId: 's-2' });
  await ready;

  const [topic] = view.querySelector('[data-list=topics]').querySelectorAll('a');
  assert.equal(topic.text, 'Light');
  assert.equal(topic.getAttribute('href'), '/content/pages/topic-lessons/TopicLessons.html?subjectId=s-2&topicId=t-2&educationLevelId=l-4');
  assert.equal(view.querySelector('[data-part=topics]').hidden, false);
});

test('FR-010: for a student with no class, the subject page lists the subject in every class', async () => {
  const { catalogue, asked } = fakeCatalogue({ place: { ...physicsInS4, level: null, topics: [] } });
  const { view, ready, shown } = placeScreen(bindSubjectLessons, catalogue, { subjectId: 's-2' });
  await ready;

  assert.equal(asked[0].educationLevelId, '');
  assert.equal(shown('crumb').text, 'Physics');
  assert.equal(shown('title').text, 'Physics Lessons');
  assert.ok(view.querySelector('[data-part=topics]').hidden);
});

test('FR-010: a subject with no lessons yet says so', async () => {
  const { ready, shown, list } = placeScreen(bindSubjectLessons, fakeCatalogue({ lessons: [] }).catalogue, { subjectId: 's-2' });
  await ready;

  assert.equal(shown('summary').text, 'No recorded lessons yet');
  assert.equal(list.text, 'No lesson in this subject yet.');
});

test('a subject that is not in the curriculum, or a link without one, is not available', async () => {
  const missing = 'This subject is not available. It may have been removed, or the link is incomplete.';
  for (const [place, query] of [[{ ...physicsInS4, subject: null }, { subjectId: 'gone' }], [apiError(404), { subjectId: 'gone' }], [physicsInS4, {}]]) {
    const { catalogue, asked } = fakeCatalogue({ place });
    const { view, ready } = placeScreen(bindSubjectLessons, catalogue, query);
    await ready;

    assert.equal(view.text, missing);
    assert.deepEqual(asked, []);
  }
});

test('FR-011: the topic page names the topic and its subject, and lists the topic\'s lessons', async () => {
  const { catalogue, asked } = fakeCatalogue({ place: { ...physicsInS4, topic: light } });
  const { ready, shown } = placeScreen(bindTopicLessons, catalogue, { subjectId: 's-2', topicId: 't-2' });
  await ready;

  assert.deepEqual(asked, [{ educationLevelId: 'l-4', subjectId: 's-2', topicId: 't-2' }]);
  assert.equal(shown('subject').text, 'Physics (S4)');
  assert.equal(shown('subject').getAttribute('href'), '/content/pages/subject-lessons/SubjectLessons.html?subjectId=s-2&educationLevelId=l-4');
  assert.equal(shown('crumb').text, 'Light');
  assert.equal(shown('badge').text, 'Topic • S4 Physics');
  assert.equal(shown('title').text, 'Light');
  assert.equal(shown('summary').text, '1 recorded lesson');
});

test('FR-011: a topic with no lessons yet says so', async () => {
  const { catalogue } = fakeCatalogue({ lessons: [], place: { ...physicsInS4, topic: light } });
  const { ready, list } = placeScreen(bindTopicLessons, catalogue, { subjectId: 's-2', topicId: 't-2' });
  await ready;

  assert.equal(list.text, 'No lesson on this topic yet.');
});

test('a topic that is not in the curriculum, or a link without one, is not available', async () => {
  const missing = 'This topic is not available. It may have been removed, or the link is incomplete.';
  for (const query of [{ subjectId: 's-2', topicId: 'gone' }, { subjectId: 's-2' }]) {
    const { catalogue, asked } = fakeCatalogue();
    const { view, ready } = placeScreen(bindTopicLessons, catalogue, query);
    await ready;

    assert.equal(view.text, missing);
    assert.deepEqual(asked, []);
  }
});

/** A catalogue of 'count' lessons, two to a page. */
const twoAtATime = count => (filters, page = 1) => {
  const all = Array.from({ length: count }, (_, i) => card(String(i + 1)));
  return { items: all.slice((page - 1) * 2, page * 2), total: count, more: page * 2 < count };
};
const showMore = list => list.querySelectorAll('button').find(button => button.text === 'Show more');

test('NFR-002, A-48: a long list is shown a page at a time; "Show more" adds the next page until all are shown', async () => {
  const { list, ready } = catalogueScreen(fakeCatalogue({ lessons: twoAtATime(5) }).catalogue);
  await ready;
  assert.deepEqual(titles(list), ['Lesson 1', 'Lesson 2']);
  assert.match(list.text, /Showing 2 of 5/);

  await showMore(list).fire('click');
  assert.deepEqual(titles(list), ['Lesson 1', 'Lesson 2', 'Lesson 3', 'Lesson 4']);
  assert.match(list.text, /Showing 4 of 5/);

  await showMore(list).fire('click');
  assert.equal(titles(list).length, 5);
  assert.equal(showMore(list), undefined);
});

test('when the next page cannot be loaded, the list stays, says why and can be tried again', async () => {
  let online = false;
  const pages = twoAtATime(3);
  const { list, ready } = catalogueScreen(fakeCatalogue({ lessons: (filters, page = 1) => {
    if (page > 1 && !online) throw new Error('No connection');
    return pages(filters, page);
  } }).catalogue);
  await ready;

  await showMore(list).fire('click');
  assert.equal(titles(list).length, 2);
  assert.match(list.text, /No connection/);

  online = true;
  await showMore(list).fire('click');
  assert.equal(titles(list).length, 3);
});

test('when answers arrive out of order, the catalogue shows the answer to the latest choice', async () => {
  const waiting = [];
  const { list, ready, field } = catalogueScreen(fakeCatalogue({ lessons: filters => (filters.access
    ? new Promise(resolve => waiting.push(() => resolve({ items: [card(filters.access)], total: 1, more: false })))
    : { items: [card('a')], total: 1, more: false }) }).catalogue);
  await ready;

  field('access').value = 'FREE';
  const free = field('access').fire('change');
  field('access').value = 'PREMIUM';
  const premium = field('access').fire('change');
  waiting.pop()();
  waiting.pop()();
  await Promise.all([free, premium]);

  assert.deepEqual(titles(list), ['Lesson PREMIUM']);
});

test('FR-010: a subject page counts every lesson, not only those shown so far', async () => {
  const { ready, shown, list } = placeScreen(bindSubjectLessons, fakeCatalogue({ lessons: twoAtATime(5) }).catalogue, { subjectId: 's-2' });
  await ready;

  assert.equal(shown('summary').text, '5 recorded lessons');
  assert.deepEqual(titles(list), ['Lesson 1', 'Lesson 2']);
});
