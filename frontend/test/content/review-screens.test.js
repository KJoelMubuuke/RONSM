// The review screens (SRS 4.3, 6.10, 14.1, 16.1, 16.2, FR-019, FR-038, FR-047, FR-049, FR-057): the queue, the review
// of one item with its checklist, sending a submission back to its creator, and the published and archived lists.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  bindApprovalDetails, bindArchivedContent, bindManagement, bindPublishedContent, bindRequestChanges, bindReviewQueue,
} from '../../src/content/ui/review-screens.js';
import { el, fakeDocument } from '../dom.js';
import { apiError } from '../fakes.js';

const APPROVAL = '/content/pages/admin-approval-details/ContentApprovalDetails.html';
const CHANGES = '/content/pages/admin-request-changes/ContentRejection.html';
const EDIT_LESSON = '/content/pages/admin-edit-lesson/EditLesson.html';
const EDIT_GUIDE = '/content/pages/admin-edit-guide/EditPremiumGuide.html';

const item = (changes = {}) => ({
  id: 'g', kind: 'premium-guides', type: 'PREMIUM_GUIDE', typeLabel: 'Premium guide', title: 'Paper 1 worked guide', description: 'Solutions',
  subject: 'Physics', level: 'S4', topic: '', access: 'PREMIUM', price: 'UGX 15,000', updated: '12 Dec 2026',
  status: 'SUBMITTED_FOR_REVIEW', statusLabel: 'Submitted for review', origin: 'Original to the platform', source: 'RONSM examiners',
  rightsConfirmed: false, paper: 'Physics Paper 1 (2024)', needsPrice: false, ...changes,
});
const lesson = (changes = {}) => item({ id: 'l', kind: 'lessons', type: 'LESSON', typeLabel: 'Recorded lesson', title: 'Refraction', access: 'FREE', price: null, paper: null, duration: '25 min', ...changes });

function fakeReview(answers = {}) {
  const asked = [];
  const answer = async (name, ...args) => {
    asked.push([name, ...args]);
    const value = answers[name];
    if (value instanceof Error) throw value;
    return typeof value === 'function' ? value(...args) : value;
  };
  return {
    asked,
    review: {
      queue: () => answer('queue'),
      item: (kind, id) => answer('item', kind, id),
      approveAndPublish: (chosen, fields) => answer('approveAndPublish', chosen, fields),
      requestChanges: (kind, id) => answer('requestChanges', kind, id),
      published: () => answer('published'),
      archived: () => answer('archived'),
      setFeatured: (chosen, featured) => answer('setFeatured', chosen, featured),
      archive: chosen => answer('archive', chosen),
      manage: (type, options) => answer('manage', type, options),
    },
  };
}

// ---- The queue ----

function queueScreen(review) {
  const waiting = el('tbody', { 'data-list': 'review' });
  const approved = el('tbody', { 'data-list': 'approved' });
  const document = fakeDocument(el('table', {}, waiting), el('table', {}, approved));
  return { waiting, approved, ready: bindReviewQueue({ waiting, approved }, { review, document }) };
}

test('SRS 14.1: each submission links to its review, with its kind, class and subject, access, and when it last changed', async () => {
  const { waiting, approved, ready } = queueScreen(fakeReview({ queue: { waiting: [item()], approved: [lesson({ status: 'APPROVED' })] } }).review);
  await ready;

  const [row] = waiting.querySelectorAll('tr');
  const links = row.querySelectorAll('a').map(a => a.getAttribute('href'));
  assert.deepEqual(links, [`${APPROVAL}?kind=premium-guides&id=g`, `${APPROVAL}?kind=premium-guides&id=g`]);
  for (const part of ['Paper 1 worked guide', 'Premium guide', 'S4 Physics', 'PREMIUM', 'UGX 15,000', '12 Dec 2026', 'Review']) {
    assert.ok(row.text.includes(part), `${part} in ${row.text}`);
  }
  assert.equal(approved.querySelectorAll('tr').length, 1);
  assert.ok(approved.text.includes('Refraction'));
});

test('empty lists say so', async () => {
  const { waiting, approved, ready } = queueScreen(fakeReview({ queue: { waiting: [], approved: [] } }).review);
  await ready;

  assert.equal(waiting.text, 'Nothing is waiting for review.');
  assert.equal(approved.text, 'Nothing is waiting to be published.');
});

test('a refusal, as for a content creator, is shown in the list', async () => {
  const { waiting, ready } = queueScreen(fakeReview({ queue: apiError(403, 'Only administrators review content') }).review);
  await ready;

  assert.equal(waiting.text, 'Only administrators review content');
});

// ---- The review of one item ----

function approvalScreen(review, kind = 'premium-guides', id = 'g') {
  const slot = name => el('span', { 'data-review': name });
  const check = name => el('input', { type: 'checkbox', name, required: '' });
  const form = el('form', { 'data-form': 'approve' },
    el('div', { 'data-part': 'guide-checks' }, check('answers'), check('working')),
    el('div', { 'data-part': 'paper-check' }, check('paper')),
    check('rights'),
    el('div', { 'data-part': 'price', hidden: '' }, el('input', { name: 'price' })),
    el('button', { type: 'submit' }));
  const view = el('div', {}, ...['title', 'type', 'status', 'meta', 'topic', 'facts', 'description', 'access', 'price', 'origin', 'source', 'rights', 'paper'].map(slot),
    el('div', { 'data-part': 'publish', hidden: '' }, form), el('a', { 'data-part': 'changes', hidden: '' }));
  const document = fakeDocument(el('nav', {}, slot('crumb')), view);
  const ready = bindApprovalDetails(view, { review, kind, id, document });
  return {
    view, form, ready,
    shown: name => document.querySelector(`[data-review=${name}]`),
    part: name => view.querySelector(`[data-part=${name}]`),
    input: name => form.querySelector(`[name=${name}]`),
    alert: () => form.querySelector('[role=alert]'),
  };
}

test('SRS 6.10, 16.1: the review page shows the item, its status, origin, attribution, rights and the paper it solves', async () => {
  const { review, asked } = fakeReview({ item: item() });
  const { ready, shown } = approvalScreen(review);
  await ready;

  assert.deepEqual(asked, [['item', 'premium-guides', 'g']]);
  assert.equal(shown('crumb').text, 'Paper 1 worked guide');
  assert.equal(shown('title').text, 'Paper 1 worked guide');
  assert.equal(shown('type').text, 'Premium guide');
  assert.equal(shown('status').text, 'Submitted for review');
  assert.equal(shown('meta').text, 'Physics • S4');
  assert.equal(shown('origin').text, 'Original to the platform');
  assert.equal(shown('source').text, 'RONSM examiners');
  assert.equal(shown('rights').text, 'Not confirmed yet');
  assert.equal(shown('paper').text, 'Physics Paper 1 (2024)');
  assert.equal(shown('price').text, 'UGX 15,000');
});

test('SRS 16.2: a guide is checked for its answers, working and paper; other kinds only for their rights (FR-038)', async () => {
  const guide = approvalScreen(fakeReview({ item: item() }).review);
  await guide.ready;
  assert.equal(guide.part('guide-checks').hidden, false);
  assert.equal(guide.part('paper-check').hidden, false);
  assert.equal(guide.input('answers').disabled, false);

  const unlinked = approvalScreen(fakeReview({ item: item({ paper: null }) }).review);
  await unlinked.ready;
  assert.equal(unlinked.part('paper-check').hidden, true);
  assert.equal(unlinked.input('paper').disabled, true);

  const other = approvalScreen(fakeReview({ item: lesson() }).review, 'lessons', 'l');
  await other.ready;
  assert.equal(other.part('guide-checks').hidden, true);
  assert.equal(other.input('answers').disabled, true);
  assert.equal(other.input('rights').disabled, false);
  assert.equal(other.shown('facts').text, '25 min');
});

test('FR-049: the price is asked for only when a premium item has none', async () => {
  const unpriced = approvalScreen(fakeReview({ item: item({ needsPrice: true, price: null }) }).review);
  await unpriced.ready;
  assert.equal(unpriced.part('price').hidden, false);
  assert.equal(unpriced.input('price').disabled, false);

  const priced = approvalScreen(fakeReview({ item: item() }).review);
  await priced.ready;
  assert.equal(priced.part('price').hidden, true);
  assert.equal(priced.input('price').disabled, true);
});

test('FR-019: a submission is approved and published or sent back; an approved item is only published; others neither', async () => {
  const cases = [
    ['SUBMITTED_FOR_REVIEW', false, 'Approve & Publish', false],
    ['APPROVED', false, 'Publish', true],
    ['PUBLISHED', true, null, true],
    ['DRAFT', true, null, true],
  ];
  for (const [status, publishHidden, button, changesHidden] of cases) {
    const { ready, part, form } = approvalScreen(fakeReview({ item: item({ status }) }).review);
    await ready;

    assert.equal(part('publish').hidden, publishHidden, status);
    if (button) assert.equal(form.querySelector('[type=submit]').text, button, status);
    assert.equal(part('changes').hidden, changesHidden, status);
  }
  const { ready, part } = approvalScreen(fakeReview({ item: item() }).review);
  await ready;
  assert.equal(part('changes').getAttribute('href'), `${CHANGES}?kind=premium-guides&id=g`);
});

test('sending the form approves and publishes the item, then shows its new status', async () => {
  let status = 'SUBMITTED_FOR_REVIEW';
  const { review, asked } = fakeReview({
    item: () => item({ status, statusLabel: status === 'PUBLISHED' ? 'Published' : 'Submitted for review' }),
    approveAndPublish: async () => { status = 'PUBLISHED'; },
  });
  const { ready, form, shown, part, alert, input } = approvalScreen(review);
  await ready;
  input('price').value = '';

  await form.fire('submit');

  assert.equal(asked[1][0], 'approveAndPublish');
  assert.equal(asked[1][1].id, 'g');
  assert.equal(asked[1][2].price, '');
  assert.equal(shown('status').text, 'Published');
  assert.equal(part('publish').hidden, false, 'the form stays visible to show its message');
  assert.equal(form.querySelector('[type=submit]').hidden, true);
  assert.equal(alert().text, '“Paper 1 worked guide” is published.');
});

test('a refusal is shown in the form', async () => {
  const { ready, form, alert } = approvalScreen(fakeReview({ item: item(), approveAndPublish: new Error('“Paper 1 worked guide” was approved, but not published: no file') }).review);
  await ready;

  await form.fire('submit');

  assert.equal(alert().text, '“Paper 1 worked guide” was approved, but not published: no file');
});

test('an unknown item is not available', async () => {
  const { ready, view } = approvalScreen(fakeReview({ item: apiError(404, 'No resource') }).review);
  await ready;

  assert.ok(view.text.startsWith('This item is not available'), view.text);
});

// ---- Requesting changes ----

function changesScreen(review) {
  const form = el('form', { 'data-form': 'request-changes' }, el('button', { type: 'submit' }));
  const view = el('div', {}, el('strong', { 'data-review': 'title' }), el('span', { 'data-review': 'status' }), el('p', { 'data-review': 'note', hidden: '' }), form);
  const document = fakeDocument(view);
  const ready = bindRequestChanges(view, { review, kind: 'lessons', id: 'l', document });
  return { view, form, ready, shown: name => view.querySelector(`[data-review=${name}]`), alert: () => form.querySelector('[role=alert]') };
}

test('FR-019: a submission is sent back to its creator as a draft', async () => {
  const { review, asked } = fakeReview({ item: lesson() });
  const { ready, form, shown, alert } = changesScreen(review);
  await ready;
  assert.equal(shown('title').text, 'Refraction');
  assert.equal(shown('status').text, 'Submitted for review');

  await form.fire('submit');

  assert.deepEqual(asked.at(-1), ['requestChanges', 'lessons', 'l']);
  assert.equal(alert().text, '“Refraction” went back to its creator as a draft.');
  assert.equal(form.querySelector('[type=submit]').hidden, true);
});

test('only a submission waiting for review can be sent back', async () => {
  const { ready, form, shown } = changesScreen(fakeReview({ item: lesson({ status: 'PUBLISHED', statusLabel: 'Published' }) }).review);
  await ready;

  assert.equal(form.hidden, true);
  assert.equal(shown('note').hidden, false);
  assert.equal(shown('note').text, 'Only a submission waiting for review can be sent back. This one is published.');
});

// ---- Published content ----

const published = (changes = {}) => lesson({ status: 'PUBLISHED', statusLabel: 'Published', published: '10 Dec 2026', featured: false, ...changes });

function publishedScreen(review, confirm = () => true) {
  const list = el('tbody', { 'data-list': 'published' });
  const view = el('section', {}, el('table', {}, list));
  const document = fakeDocument(view);
  return {
    list, view, ready: bindPublishedContent(view, { review, document, confirm }),
    rows: () => list.querySelectorAll('tr'),
    button: (row, text) => row.querySelectorAll('button').find(found => found.textContent === text),
    alert: () => view.querySelector('[role=alert]'),
  };
}

test('SRS 6.10: each published item links to its page, with its kind, class and subject, the day it was published, and whether it is featured', async () => {
  const { ready, rows, button } = publishedScreen(fakeReview({ published: [published({ featured: true }), item({ status: 'PUBLISHED', statusLabel: 'Published', published: '09 Dec 2026' })] }).review);
  await ready;

  const [featured, other] = rows();
  assert.deepEqual(featured.querySelectorAll('a').map(a => a.getAttribute('href')), [`${APPROVAL}?kind=lessons&id=l`]);
  for (const part of ['Refraction', 'Recorded lesson', 'S4 Physics', '10 Dec 2026', 'Published', 'Featured']) {
    assert.ok(featured.text.includes(part), `${part} in ${featured.text}`);
  }
  assert.deepEqual(featured.querySelectorAll('button').map(found => found.textContent), ['Stop featuring', 'Archive']);
  assert.ok(!other.text.includes('Featured'), other.text);
  assert.ok(button(other, 'Feature'));
});

test('an empty published list says so, and a refusal is shown in it', async () => {
  const empty = publishedScreen(fakeReview({ published: [] }).review);
  await empty.ready;
  assert.equal(empty.list.text, 'Nothing is published yet.');

  const refused = publishedScreen(fakeReview({ published: apiError(403, 'Only administrators manage content') }).review);
  await refused.ready;
  assert.equal(refused.list.text, 'Only administrators manage content');
});

test('FR-057: Feature features the item, then the list is shown again', async () => {
  let featured = false;
  const { review, asked } = fakeReview({ published: () => [published({ featured })], setFeatured: async (_, value) => { featured = value; } });
  const { ready, rows, button, alert } = publishedScreen(review);
  await ready;

  await button(rows()[0], 'Feature').fire('click');

  assert.deepEqual(asked.map(([name, chosen, value]) => (name === 'setFeatured' ? [name, chosen.id, value] : [name])), [['published'], ['setFeatured', 'l', true], ['published']]);
  assert.ok(rows()[0].text.includes('Featured'));
  assert.equal(alert().text, '“Refraction” is featured on the home screen.');

  await button(rows()[0], 'Stop featuring').fire('click');

  assert.deepEqual(asked.at(-2).slice(2), [false]);
  assert.equal(alert().text, '“Refraction” is no longer featured.');
});

test('SRS 4.3, FR-047: Archive asks first, then archives the item and shows the list without it', async () => {
  let archived = false;
  const questions = [];
  const { review, asked } = fakeReview({ published: () => (archived ? [] : [published()]), archive: async () => { archived = true; } });
  const { ready, rows, button, alert, list } = publishedScreen(review, question => { questions.push(question); return true; });
  await ready;

  await button(rows()[0], 'Archive').fire('click');

  assert.deepEqual(questions, ['Archive “Refraction”? Students can no longer find or open it, except those who bought it. It cannot be published again.']);
  assert.deepEqual(asked.map(([name, chosen]) => (name === 'archive' ? [name, chosen.id] : [name])), [['published'], ['archive', 'l'], ['published']]);
  assert.equal(list.text, 'Nothing is published yet.');
  assert.equal(alert().text, '“Refraction” is archived. It is listed under Archived Content.');
});

test('nothing is archived when the administrator says no', async () => {
  const { review, asked } = fakeReview({ published: [published()] });
  const { ready, rows, button } = publishedScreen(review, () => false);
  await ready;

  await button(rows()[0], 'Archive').fire('click');

  assert.deepEqual(asked, [['published']]);
});

test("while a step runs, the row's buttons are disabled; a refusal is shown and they work again", async () => {
  let during;
  const { ready, rows, button, alert } = publishedScreen(fakeReview({
    published: [published()],
    setFeatured: () => { during = rows()[0].querySelectorAll('button').map(found => found.disabled); throw apiError(409, 'Archived resources are read-only'); },
  }).review);
  await ready;

  await button(rows()[0], 'Feature').fire('click');

  assert.deepEqual(during, [true, true]);
  assert.equal(alert().text, 'Archived resources are read-only');
  assert.deepEqual(rows()[0].querySelectorAll('button').map(found => found.disabled), [false, false]);
});

// ---- Archived content ----

function archivedScreen(review) {
  const list = el('div', { 'data-list': 'archived' });
  const view = el('section', {}, list);
  return { list, ready: bindArchivedContent(view, { review, document: fakeDocument(view) }) };
}

test('SRS 4.3: each archived item links to its page, with its kind, class and subject, and the day it was archived', async () => {
  const { list, ready } = archivedScreen(fakeReview({ archived: [lesson({ status: 'ARCHIVED', statusLabel: 'Archived', archived: '11 Dec 2026' })] }).review);
  await ready;

  assert.deepEqual(list.querySelectorAll('a').map(a => a.getAttribute('href')), [`${APPROVAL}?kind=lessons&id=l`]);
  for (const part of ['Refraction', 'Recorded lesson', 'S4 Physics', 'Archived on 11 Dec 2026', 'Archived']) {
    assert.ok(list.text.includes(part), `${part} in ${list.text}`);
  }
});

test('an empty archived list says so, and a refusal is shown in it', async () => {
  const empty = archivedScreen(fakeReview({ archived: [] }).review);
  await empty.ready;
  assert.equal(empty.list.text, 'Nothing is archived.');

  const refused = archivedScreen(fakeReview({ archived: apiError(403, 'Only administrators manage content') }).review);
  await refused.ready;
  assert.equal(refused.list.text, 'Only administrators manage content');
});

// ---- Management lists ----

function managementScreen(review, type, own = false) {
  const list = el('tbody', { 'data-list': 'manage' });
  const view = el('section', {}, el('table', {}, list));
  return { list, ready: bindManagement(view, { review, type, own, document: fakeDocument(view) }), rows: () => list.querySelectorAll('tr') };
}
const cellsOf = row => row.querySelectorAll('td').map(found => found.text);

test('SRS 6.10, 14.1: each lesson shows its length, class and subject, access and status, and leads to its page', async () => {
  const { review, asked } = fakeReview({ manage: [lesson({ status: 'DRAFT', statusLabel: 'Draft' }), lesson({ id: 'k', title: 'Lenses', featured: true, status: 'PUBLISHED', statusLabel: 'Published' }), lesson({ id: 'w', title: 'Waves' })] });
  const { ready, rows } = managementScreen(review, 'LESSON');
  await ready;

  assert.deepEqual(asked, [['manage', 'LESSON', { own: false }]]);
  const [draft, published, submitted] = rows();
  assert.deepEqual(cellsOf(draft), ['Refraction25 min', 'S4 Physics', 'FREE', 'Draft', 'ViewEdit']);
  assert.deepEqual(draft.querySelectorAll('a').map(a => a.getAttribute('href')), [`${APPROVAL}?kind=lessons&id=l`, `${APPROVAL}?kind=lessons&id=l`, `${EDIT_LESSON}?kind=lessons&id=l`]);
  assert.equal(cellsOf(published)[3], 'PublishedFeatured');
  assert.equal(cellsOf(submitted).at(-1), 'ReviewEdit', 'what waits for review or publishing is reviewed');
});

test('each kind shows its own columns: a material its type, a paper its examination and year, a guide its paper and price', async () => {
  const material = managementScreen(fakeReview({ manage: [lesson({ id: 'm', kind: 'materials', type: 'ACADEMIC_MATERIAL', title: 'Waves notes', duration: undefined, materialType: 'Notes' })] }).review, 'ACADEMIC_MATERIAL');
  await material.ready;
  assert.deepEqual(cellsOf(material.rows()[0]), ['Waves notes', 'Notes', 'S4 Physics', 'Submitted for review', 'Review']);

  const paper = managementScreen(fakeReview({ manage: [lesson({ id: 'p', kind: 'question-papers', type: 'QUESTION_PAPER', title: 'Physics Paper 1', duration: undefined, examinationType: 'Past paper', year: 2024 })] }).review, 'QUESTION_PAPER');
  await paper.ready;
  assert.deepEqual(cellsOf(paper.rows()[0]), ['Physics Paper 1Past paper • 2024', 'S4 Physics', 'FREE', 'Submitted for review', 'Review']);

  const guides = managementScreen(fakeReview({ manage: [item(), item({ id: 'h', title: 'Unlinked guide', paper: null, price: null })] }).review, 'PREMIUM_GUIDE');
  await guides.ready;
  assert.deepEqual(cellsOf(guides.rows()[0]), ['Paper 1 worked guide', 'Physics Paper 1 (2024)', 'UGX 15,000', 'Submitted for review', 'ReviewEdit']);
  assert.equal(guides.rows()[0].querySelectorAll('a').at(-1).getAttribute('href'), `${EDIT_GUIDE}?kind=premium-guides&id=g`);
  assert.deepEqual(cellsOf(guides.rows()[1]).slice(1, 3), ['No linked paper', 'No price yet']);
});

test("SRS 4.2: a content creator sees their own work, without the administrators' review links", async () => {
  const { review, asked } = fakeReview({ manage: [lesson({ status: 'DRAFT', statusLabel: 'Draft' })] });
  const { ready, rows } = managementScreen(review, 'LESSON', true);
  await ready;

  assert.deepEqual(asked, [['manage', 'LESSON', { own: true }]]);
  assert.equal(rows()[0].querySelectorAll('a').length, 0);
  assert.deepEqual(cellsOf(rows()[0]), ['Refraction25 min', 'S4 Physics', 'FREE', 'Draft', '']);
});

test('an empty list says so, naming the kind, and a refusal is shown in it', async () => {
  const empty = managementScreen(fakeReview({ manage: [] }).review, 'PREMIUM_GUIDE');
  await empty.ready;
  assert.equal(empty.list.text, 'No premium guides yet.');

  const refused = managementScreen(fakeReview({ manage: apiError(403, 'Only administrators manage content') }).review, 'LESSON');
  await refused.ready;
  assert.equal(refused.list.text, 'Only administrators manage content');
});

test('FR-051: lessons and guides can be edited, but not once archived; materials and papers have no edit screen', async () => {
  const lessons = managementScreen(fakeReview({ manage: [lesson({ status: 'ARCHIVED', statusLabel: 'Archived' })] }).review, 'LESSON');
  await lessons.ready;
  assert.equal(cellsOf(lessons.rows()[0]).at(-1), 'View');

  const material = managementScreen(fakeReview({ manage: [lesson({ id: 'm', kind: 'materials', type: 'ACADEMIC_MATERIAL', duration: undefined, materialType: 'Notes' })] }).review, 'ACADEMIC_MATERIAL');
  await material.ready;
  assert.equal(cellsOf(material.rows()[0]).at(-1), 'Review');
});
