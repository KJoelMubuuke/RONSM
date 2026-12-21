// The screens for academic materials, question papers and premium guides (SRS 6.3 to 6.5, 8.3, 8.4), tested with a
// fake catalogue, as the lesson screens are in lesson-screens.test.js.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  bindMaterialsCatalogue, bindPapersLibrary, bindGuidesCatalogue,
  bindMaterialsBySubject, bindPapersBySubject, bindGuidesBySubject,
  bindMaterialDetails, bindPaperDetails, bindGuideDetails,
} from '../../src/content/ui/document-screens.js';
import { el, fakeDocument } from '../dom.js';
import { apiError } from '../fakes.js';

const levels = [{ id: 'l-3', code: 'S3', name: 'Senior 3' }, { id: 'l-4', code: 'S4', name: 'Senior 4' }];
const subjects = [{ id: 's-1', name: 'Biology' }, { id: 's-2', name: 'Physics' }];
const place = { level: levels[1], subject: subjects[1], topic: null, topics: [] };
const common = { description: 'About it', subject: 'Physics', level: 'S4', topic: '', access: 'FREE', price: null, educationLevelId: 'l-4', subjectId: 's-2', topicId: null };
const material = (id, changes = {}) => ({ ...common, id, title: `Material ${id}`, materialType: 'Formula sheet', updated: '12 Nov 2026', ...changes });
const paper = (id, changes = {}) => ({ ...common, id, title: `Paper ${id}`, examinationType: 'Past paper', year: 2024, source: 'UNEB', guides: [], ...changes });
const guide = (id, changes = {}) => ({ ...common, id, title: `Guide ${id}`, access: 'PREMIUM', price: 'UGX 15,000', questionPaperId: 'p-1', ...changes });

/** A catalogue answering with the given resources; it records each listing and each resource it is asked for. */
function fakeCatalogue(answers = {}) {
  const asked = [];
  const listing = name => async filters => {
    asked.push(filters);
    const items = answers[name] ?? [];
    return { items, total: answers.total ?? items.length, more: false };
  };
  const one = name => async id => {
    asked.push(id);
    const answer = answers[name];
    if (answer instanceof Error) throw answer;
    return typeof answer === 'function' ? answer(id) : answer;
  };
  const catalogue = {
    choices: async () => ({ levels, subjects, levelId: 'l-4' }),
    topicsOf: async subjectId => (subjectId === 's-2' ? [{ id: 't-2', subjectId, name: 'Light' }] : []),
    paperYears: async () => [2024, 2022],
    place: async () => answers.place ?? place,
    materials: listing('materials'), papers: listing('papers'), guides: listing('guides'),
    material: one('material'), paper: one('paper'), guide: one('guide'),
  };
  return { catalogue, asked };
}

const options = select => select.querySelectorAll('option').map(option => option.text);

function catalogueScreen(bind, catalogue, names) {
  const fields = names.map(name => (name === 'keyword' ? el('input', { name }) : el('select', { name })));
  const filters = el('form', {}, ...fields, el('button', { type: 'submit' }));
  const list = el('div', {});
  const document = fakeDocument(filters, list);
  const ready = bind({ filters, list }, { catalogue, document });
  return { list, ready, field: name => filters.querySelector(`[name=${name}]`) };
}

test('FR-021: the materials filters list the curriculum, and the first list is for the student\'s class', async () => {
  const { catalogue, asked } = fakeCatalogue();
  const { ready, field } = catalogueScreen(bindMaterialsCatalogue, catalogue, ['educationLevelId', 'subjectId', 'topicId', 'materialType', 'access', 'keyword']);
  await ready;

  assert.deepEqual(options(field('educationLevelId')), ['All classes', 'Senior 3 (S3)', 'Senior 4 (S4)']);
  assert.deepEqual(options(field('subjectId')), ['All subjects', 'Biology', 'Physics']);
  assert.deepEqual(options(field('topicId')), ['All topics']);
  assert.equal(asked[0].educationLevelId, 'l-4');
});

test('FR-028, FR-029: one card per material with its subject, class, kind, update date and access, as text', async () => {
  const { catalogue } = fakeCatalogue({ materials: [material('m', { title: '<i>Optics</i>' })] });
  const { list, ready } = catalogueScreen(bindMaterialsCatalogue, catalogue, ['educationLevelId', 'subjectId']);
  await ready;

  const [article] = list.querySelectorAll('article');
  const [where, open] = article.querySelectorAll('a');
  assert.equal(article.querySelector('h3').text, '<i>Optics</i>');
  assert.ok(article.text.includes('Formula sheet • Updated 12 Nov 2026'));
  assert.ok(article.text.includes('FREE'));
  assert.equal(where.text, 'Physics • S4');
  assert.equal(where.getAttribute('href'), '/content/pages/materials-subject/MaterialsBySubject.html?subjectId=s-2&educationLevelId=l-4');
  assert.equal(open.getAttribute('href'), '/content/pages/material-details/MaterialDetails.html?id=m');
});

test('FR-028: choosing a kind of material or an access lists the materials again', async () => {
  const { catalogue, asked } = fakeCatalogue();
  const { ready, field } = catalogueScreen(bindMaterialsCatalogue, catalogue, ['educationLevelId', 'subjectId', 'materialType', 'access']);
  await ready;

  field('materialType').value = 'NOTES';
  await field('materialType').fire('change');
  field('access').value = 'PREMIUM';
  await field('access').fire('change');

  assert.deepEqual(asked.slice(1).map(f => [f.materialType, f.access]), [['NOTES', ''], ['NOTES', 'PREMIUM']]);
});

test('FR-021: when no material matches, the list says so', async () => {
  const { list, ready } = catalogueScreen(bindMaterialsCatalogue, fakeCatalogue().catalogue, ['educationLevelId', 'subjectId']);
  await ready;

  assert.equal(list.text, 'No material matches these filters yet.');
});

test('FR-033: the year filter offers the years of the published papers', async () => {
  const { ready, field } = catalogueScreen(bindPapersLibrary, fakeCatalogue().catalogue, ['educationLevelId', 'subjectId', 'topicId', 'year', 'examinationType', 'keyword']);
  await ready;

  assert.deepEqual(options(field('year')), ['All years', '2024', '2022']);
});

test('FR-031 to FR-033, FR-040: choosing a year or an examination type lists the papers again', async () => {
  const { catalogue, asked } = fakeCatalogue();
  const { ready, field } = catalogueScreen(bindPapersLibrary, catalogue, ['educationLevelId', 'subjectId', 'year', 'examinationType']);
  await ready;

  field('year').value = '2024';
  await field('year').fire('change');
  field('examinationType').value = 'PAST_PAPER';
  await field('examinationType').fire('change');

  assert.deepEqual(asked.slice(1).map(f => [f.year, f.examinationType]), [['2024', ''], ['2024', 'PAST_PAPER']]);
});

test('FR-036, SRS 8.3: one card per paper with its subject, class, examination type, year and source', async () => {
  const { catalogue } = fakeCatalogue({ papers: [paper('p-1')] });
  const { list, ready } = catalogueScreen(bindPapersLibrary, catalogue, ['educationLevelId', 'subjectId']);
  await ready;

  const [article] = list.querySelectorAll('article');
  const links = article.querySelectorAll('a');
  assert.ok(article.text.includes('Past paper • Year 2024 • Source: UNEB'));
  assert.equal(links[0].getAttribute('href'), '/content/pages/question-papers-subject/QuestionPapersBySubject.html?subjectId=s-2&educationLevelId=l-4');
  assert.equal(links[1].getAttribute('href'), '/content/pages/question-paper-details/QuestionPaperDetails.html?id=p-1');
  assert.equal(links.length, 2, 'no guide, no guide link');
});

test('FR-039, SRS 8.3: a paper card leads to its guide, or to the paper when several guides solve it', async () => {
  const one = paper('p-1', { guides: [{ id: 'g-1', title: 'Guide g-1' }] });
  const two = paper('p-2', { guides: [{ id: 'g-1', title: 'Guide g-1' }, { id: 'g-2', title: 'Guide g-2' }] });
  const { list, ready } = catalogueScreen(bindPapersLibrary, fakeCatalogue({ papers: [one, two] }).catalogue, ['educationLevelId', 'subjectId']);
  await ready;

  const [first, second] = list.querySelectorAll('article').map(article => article.querySelectorAll('a').at(-1));
  assert.equal(first.text, 'Premium Guide');
  assert.equal(first.getAttribute('href'), '/content/pages/premium-guide-details/PremiumGuideDetails.html?id=g-1');
  assert.equal(second.text, 'Premium Guides');
  assert.equal(second.getAttribute('href'), '/content/pages/question-paper-details/QuestionPaperDetails.html?id=p-2');
});

test('FR-041, FR-042: one card per guide with its subject, class and price, and the way to its page', async () => {
  const { catalogue, asked } = fakeCatalogue({ guides: [guide('g-1')] });
  const { list, ready } = catalogueScreen(bindGuidesCatalogue, catalogue, ['educationLevelId', 'subjectId', 'keyword']);
  await ready;

  const [article] = list.querySelectorAll('article');
  const [where, open] = article.querySelectorAll('a');
  assert.equal(asked[0].educationLevelId, 'l-4');
  assert.ok(article.text.includes('PREMIUM'));
  assert.ok(article.text.includes('UGX 15,000'));
  assert.equal(where.getAttribute('href'), '/content/pages/premium-guides-subject/PremiumGuidesBySubject.html?subjectId=s-2&educationLevelId=l-4');
  assert.equal(open.getAttribute('href'), '/content/pages/premium-guide-details/PremiumGuideDetails.html?id=g-1');
});

function subjectScreen(bind, catalogue, query) {
  const view = el('div', {}, el('h1', { 'data-place': 'title' }), el('p', { 'data-place': 'summary' }), el('div', { 'data-list': 'resources' }));
  const crumb = el('span', { 'data-place': 'crumb' });
  const document = fakeDocument(el('nav', {}, crumb), view);
  const ready = bind(view, { catalogue, query, document });
  const shown = name => document.querySelector(`[data-place=${name}]`);
  return { view, ready, shown, list: view.querySelector('[data-list=resources]') };
}

test('FR-021, FR-031, FR-032, FR-041: each subject page names the subject and class, and lists what it has for that class', async () => {
  const pages = [
    [bindMaterialsBySubject, { materials: [material('m')] }, 'S4 Physics Academic Materials', '1 academic material'],
    [bindPapersBySubject, { papers: [paper('p'), paper('q')] }, 'S4 Physics Question Papers', '2 question papers'],
    [bindGuidesBySubject, { guides: [guide('g')] }, 'S4 Physics Premium Guides', '1 premium guide'],
  ];
  for (const [bind, answers, title, summary] of pages) {
    const { catalogue, asked } = fakeCatalogue(answers);
    const { ready, shown, list } = subjectScreen(bind, catalogue, { subjectId: 's-2' });
    await ready;

    assert.deepEqual(asked, [{ educationLevelId: 'l-4', subjectId: 's-2' }]);
    assert.equal(shown('crumb').text, 'Physics (S4)');
    assert.equal(shown('title').text, title);
    assert.equal(shown('summary').text, summary);
    assert.equal(list.querySelectorAll('article').length, Object.values(answers)[0].length);
  }
});

test('a subject page with nothing yet says so', async () => {
  const pages = [[bindMaterialsBySubject, 'No material in this subject yet.'], [bindPapersBySubject, 'No question paper in this subject yet.'], [bindGuidesBySubject, 'No premium guide in this subject yet.']];
  for (const [bind, none] of pages) {
    const { ready, list } = subjectScreen(bind, fakeCatalogue().catalogue, { subjectId: 's-2', educationLevelId: 'l-4' });
    await ready;

    assert.equal(list.text, none);
  }
});

test('a subject page for a subject that is not in the curriculum, or without one, is not available', async () => {
  for (const [answers, query] of [[{ place: { ...place, subject: null } }, { subjectId: 'gone' }], [{}, {}]]) {
    const { catalogue, asked } = fakeCatalogue(answers);
    const { view, ready } = subjectScreen(bindPapersBySubject, catalogue, query);
    await ready;

    assert.equal(view.text, 'This subject is not available. It may have been removed, or the link is incomplete.');
    assert.deepEqual(asked, []);
  }
});

/** As on the pages: the breadcrumb is above the panel; a paper's guides and a guide's paper are parts of their own. */
function detailsScreen(bind, catalogue, id = 'x') {
  const slot = name => el('span', { 'data-resource': name });
  const view = el('div', {}, el('a', { 'data-resource': 'meta' }), slot('access'), el('h1', { 'data-resource': 'title' }),
    slot('facts'), slot('topic'), el('p', { 'data-resource': 'description' }), el('p', { 'data-resource': 'price', hidden: '' }),
    el('div', { 'data-part': 'guides', hidden: '' }, el('div', { 'data-list': 'guides' })),
    el('div', { 'data-part': 'paper', hidden: '' }, el('strong', { 'data-resource': 'paper' }), el('a', { 'data-resource': 'paper-link' })),
    el('span', { 'data-part': 'download', hidden: '' }), el('span', { 'data-part': 'preview', hidden: '' }),
    el('span', { 'data-part': 'buy', hidden: '' }, el('a', { 'data-resource': 'buy' })));
  const document = fakeDocument(el('nav', {}, slot('crumb')), view);
  const ready = bind(view, { catalogue, id, document });
  const shown = name => document.querySelector(`[data-resource=${name}]`);
  const part = name => view.querySelector(`[data-part=${name}]`);
  return { view, ready, shown, part };
}

test('FR-022, FR-028, FR-029: the material page shows its title, subject, class, kind, access, update date and description', async () => {
  const { catalogue, asked } = fakeCatalogue({ material: material('m', { title: 'Formula sheet', topic: 'Light' }) });
  const { ready, shown } = detailsScreen(bindMaterialDetails, catalogue, 'm');
  await ready;

  assert.deepEqual(asked, ['m']);
  assert.equal(shown('crumb').text, 'Formula sheet');
  assert.equal(shown('title').text, 'Formula sheet');
  assert.equal(shown('meta').text, 'Physics • S4 • Formula sheet');
  assert.equal(shown('meta').getAttribute('href'), '/content/pages/materials-subject/MaterialsBySubject.html?subjectId=s-2&educationLevelId=l-4');
  assert.equal(shown('access').text, 'FREE');
  assert.equal(shown('facts').text, 'Updated 12 Nov 2026');
  assert.equal(shown('topic').text, 'Topic: Light');
  assert.equal(shown('topic').hidden, false);
  assert.equal(shown('description').text, 'About it');
  assert.ok(shown('price').hidden);
});

test('FR-028: a premium material page shows its price', async () => {
  const { catalogue } = fakeCatalogue({ material: material('m', { access: 'PREMIUM', price: 'UGX 3,000' }) });
  const { ready, shown } = detailsScreen(bindMaterialDetails, catalogue, 'm');
  await ready;

  assert.equal(shown('access').text, 'PREMIUM');
  assert.equal(shown('price').text, 'Price: UGX 3,000');
  assert.equal(shown('price').hidden, false);
});

test('FR-044, SRS 12.1: a premium material or guide page leads to buying it; a free material or paper does not', async () => {
  const pages = [
    [bindGuideDetails, { guide: guide('g-1'), paper: apiError(404) }, 'g-1', 'kind=premium-guides&id=g-1'],
    [bindMaterialDetails, { material: material('m', { access: 'PREMIUM', price: 'UGX 3,000' }) }, 'm', 'kind=materials&id=m'],
  ];
  for (const [bind, answers, id, query] of pages) {
    const { ready, shown, part } = detailsScreen(bind, fakeCatalogue(answers).catalogue, id);
    await ready;

    assert.equal(part('buy').hidden, false);
    assert.equal(shown('buy').getAttribute('href'), `/commerce/pages/purchase-confirmation/PurchaseConfirmation.html?${query}`);
  }
  for (const [bind, answers, id] of [[bindMaterialDetails, { material: material('m') }, 'm'], [bindPaperDetails, { paper: paper('p-1') }, 'p-1']]) {
    const { ready, part } = detailsScreen(bind, fakeCatalogue(answers).catalogue, id);
    await ready;

    assert.ok(part('buy').hidden);
  }
});

test('FR-036: the paper page shows its subject, class, examination type, year and source', async () => {
  const { catalogue } = fakeCatalogue({ paper: paper('p-1') });
  const { ready, shown, part } = detailsScreen(bindPaperDetails, catalogue, 'p-1');
  await ready;

  assert.equal(shown('meta').text, 'Physics • S4 • Past paper');
  assert.equal(shown('meta').getAttribute('href'), '/content/pages/question-papers-subject/QuestionPapersBySubject.html?subjectId=s-2&educationLevelId=l-4');
  assert.equal(shown('facts').text, 'Year 2024 • Source: UNEB');
  assert.ok(part('guides').hidden, 'no guide, no offer');
});

test('FR-039, SRS 6.4: the paper page offers each guide that solves it', async () => {
  const { catalogue } = fakeCatalogue({ paper: paper('p-1', { guides: [{ id: 'g-1', title: 'Worked answers' }] }) });
  const { ready, part } = detailsScreen(bindPaperDetails, catalogue, 'p-1');
  await ready;

  const [offer] = part('guides').querySelectorAll('a');
  assert.equal(part('guides').hidden, false);
  assert.equal(offer.text, 'View Premium Guide: Worked answers');
  assert.equal(offer.getAttribute('href'), '/content/pages/premium-guide-details/PremiumGuideDetails.html?id=g-1');
});

test('FR-042, SRS 8.4: the guide page shows its title, subject, class, price and the paper it solves', async () => {
  const { catalogue, asked } = fakeCatalogue({ guide: guide('g-1', { title: 'Worked answers' }), paper: paper('p-1', { title: 'Physics Paper 1 (2024)' }) });
  const { ready, shown, part } = detailsScreen(bindGuideDetails, catalogue, 'g-1');
  await ready;

  assert.deepEqual(asked, ['g-1', 'p-1']);
  assert.equal(shown('title').text, 'Worked answers');
  assert.equal(shown('meta').text, 'Physics • S4');
  assert.equal(shown('meta').getAttribute('href'), '/content/pages/premium-guides-subject/PremiumGuidesBySubject.html?subjectId=s-2&educationLevelId=l-4');
  assert.equal(shown('access').text, 'PREMIUM');
  assert.equal(shown('price').text, 'Price: UGX 15,000');
  assert.ok(shown('topic').hidden, 'filed under no topic: no empty line');
  assert.equal(part('paper').hidden, false);
  assert.equal(shown('paper').text, 'Physics Paper 1 (2024)');
  assert.equal(shown('paper-link').getAttribute('href'), '/content/pages/question-paper-details/QuestionPaperDetails.html?id=p-1');
});

test('FR-039: a guide whose paper is not published, or that names none, shows no paper', async () => {
  for (const [guideAnswer, paperAnswer] of [[guide('g-1'), apiError(404)], [guide('g-1', { questionPaperId: null }), paper('p-1')]]) {
    const { catalogue } = fakeCatalogue({ guide: guideAnswer, paper: paperAnswer });
    const { ready, part } = detailsScreen(bindGuideDetails, catalogue, 'g-1');
    await ready;

    assert.ok(part('paper').hidden);
  }
});

test('a material, paper or guide that cannot be found, or a link without an id, is not available', async () => {
  const pages = [[bindMaterialDetails, 'material', 'material'], [bindPaperDetails, 'paper', 'question paper'], [bindGuideDetails, 'guide', 'guide']];
  for (const [bind, name, what] of pages) {
    for (const [answers, id] of [[{ [name]: apiError(404) }, 'gone'], [{}, null]]) {
      const { view, ready } = detailsScreen(bind, fakeCatalogue(answers).catalogue, id);
      await ready;

      assert.equal(view.text, `This ${what} is not available. It may have been removed, or the link is incomplete.`);
    }
  }
});

test('FR-025, FR-035: the download button shows only for a material or paper that may be downloaded', async () => {
  for (const [bind, name, item] of [[bindMaterialDetails, 'material', material], [bindPaperDetails, 'paper', paper]]) {
    for (const downloadable of [true, false]) {
      const { ready, part } = detailsScreen(bind, fakeCatalogue({ [name]: item('x', { downloadable }) }).catalogue);
      await ready;

      assert.equal(part('download').hidden, !downloadable, `${name}, downloadable: ${downloadable}`);
    }
  }
});

test('FR-043: the preview button shows only for a guide that has a free sample', async () => {
  for (const previewAvailable of [true, false]) {
    const { ready, part } = detailsScreen(bindGuideDetails, fakeCatalogue({ guide: guide('g', { previewAvailable, questionPaperId: null }) }).catalogue);
    await ready;

    assert.equal(part('preview').hidden, !previewAvailable);
  }
});
