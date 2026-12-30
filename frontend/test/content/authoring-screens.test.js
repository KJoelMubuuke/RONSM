// The Add screens (FR-018, FR-027, FR-037, FR-039, FR-049, SRS 9.3, 16.1): the curriculum to classify the resource,
// its files, access and price, origin and attribution; sending the form uploads the files and submits the resource
// for review.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindAddGuide, bindAddLesson, bindAddMaterial, bindAddPaper, bindEditForm } from '../../src/content/ui/authoring-screens.js';
import { el, fakeDocument } from '../dom.js';
import { apiError } from '../fakes.js';

const levels = [{ id: 'l-3', code: 'S3', name: 'Senior 3' }, { id: 'l-4', code: 'S4', name: 'Senior 4' }];
const subjects = [{ id: 's-1', name: 'Biology' }, { id: 's-2', name: 'Physics' }];
const papers = [{ id: 'p-1', title: 'Physics Paper 1 (2024)', subjectId: 's-2', educationLevelId: 'l-4' }, { id: 'p-2', title: 'Biology Paper 2 (2023)', subjectId: 's-1', educationLevelId: 'l-4' }];
const askedPapers = [];
const catalogue = {
  choices: async () => ({ levels, subjects, levelId: '' }),
  topicsOf: async subjectId => (subjectId === 's-2' ? [{ id: 't-2', subjectId, name: 'Light' }] : []),
  papers: async filters => {
    askedPapers.push(filters);
    return papers.filter(paper => (!filters.subjectId || paper.subjectId === filters.subjectId) && (!filters.educationLevelId || paper.educationLevelId === filters.educationLevelId));
  },
};
const options = select => select.querySelectorAll('option').map(option => option.text);

/** A form with the curriculum, the given file inputs and other fields, bound by 'bind'. */
function addScreen(bind, method, { files = ['file'], extra = [], answer = async fields => ({ id: 'r-1', title: fields.title.trim() }), curriculum = catalogue } = {}) {
  const received = [];
  const authoring = { [method]: async (fields, chosen) => { received.push([fields, chosen]); return answer(fields, chosen); } };
  const select = name => el('select', { name });
  const input = (name, attributes = {}) => el('input', { name, ...attributes });
  const form = el('form', {},
    input('title'), el('textarea', { name: 'description' }), select('educationLevelId'), select('subjectId'), select('topicId'),
    ...files.map(name => input(name, { type: 'file' })), ...extra.map(make => make({ select, input })),
    select('origin'), input('attribution'), el('button', { type: 'submit' }));
  const document = fakeDocument(form);
  const ready = bind(form, { authoring, catalogue: curriculum, document });
  const field = name => form.querySelector(`[name=${name}]`);
  return { form, field, ready, received, alert: () => form.querySelector('[role=alert]') };
}
const access = ({ select, input }) => el('div', {}, select('access'), el('div', { 'data-part': 'price', hidden: '' }, input('price')));

test('FR-027: the form offers the curriculum\'s classes and subjects, and the chosen subject\'s topics', async () => {
  const { field, ready } = addScreen(bindAddMaterial, 'addMaterial', { extra: [access] });
  await ready;

  assert.deepEqual(options(field('educationLevelId')), ['Choose a class', 'Senior 3 (S3)', 'Senior 4 (S4)']);
  assert.deepEqual(options(field('subjectId')), ['Choose a subject', 'Biology', 'Physics']);
  field('subjectId').value = 's-2';
  await field('subjectId').fire('change');
  assert.deepEqual(options(field('topicId')), ['No topic', 'Light']);
});

test('FR-049: the price is asked for only when the resource is premium', async () => {
  const { form, field, ready } = addScreen(bindAddMaterial, 'addMaterial', { extra: [access] });
  await ready;
  const price = form.querySelector('[data-part=price]');

  assert.equal(price.hidden, true);
  field('access').value = 'PREMIUM';
  await field('access').fire('change');
  assert.equal(price.hidden, false);
  field('access').value = 'FREE';
  await field('access').fire('change');
  assert.equal(price.hidden, true);
});

test('SRS 9.3, FR-027: sending the form uploads the chosen file, adds the material and says it waits for review', async () => {
  const { form, field, ready, received, alert } = addScreen(bindAddMaterial, 'addMaterial', { extra: [access] });
  await ready;
  const file = { name: 'sheet.pdf', type: 'application/pdf', size: 1200 };
  field('title').value = 'Optics formula sheet';
  field('file').files = [file];

  await form.fire('submit');

  assert.equal(received.length, 1);
  assert.equal(received[0][0].title, 'Optics formula sheet');
  assert.deepEqual(received[0][1], { file });
  assert.equal(alert().text, '“Optics formula sheet” was submitted for review.');
});

test('a refusal is shown in the form', async () => {
  const { form, ready, alert } = addScreen(bindAddMaterial, 'addMaterial', { extra: [access], answer: async () => { throw apiError(400, 'A title is required'); } });
  await ready;

  await form.fire('submit');

  assert.equal(alert().text, 'A title is required');
});

test('a lesson must have a topic, so its form asks for one rather than offering none', async () => {
  const { field, ready } = addScreen(bindAddLesson, 'addLesson', { files: ['video', 'transcript'], extra: [access] });
  await ready;
  field('subjectId').value = 's-2';
  await field('subjectId').fire('change');

  assert.deepEqual(options(field('topicId')), ['Choose a topic', 'Light']);
});

test('FR-018, FR-017: Add Lesson sends the video, and the transcript when one is chosen', async () => {
  const { form, field, ready, received, alert } = addScreen(bindAddLesson, 'addLesson', { files: ['video', 'transcript'], extra: [access] });
  await ready;
  const video = { name: 'refraction.mp4' };
  field('title').value = 'Refraction';
  field('video').files = [video];

  await form.fire('submit');

  assert.deepEqual(received[0][1], { video, transcript: null });
  assert.equal(alert().text, '“Refraction” was submitted for review.');
});

test('FR-037: Add Question Paper sends the paper\'s file and its fields', async () => {
  const { form, field, ready, received } = addScreen(bindAddPaper, 'addPaper', { extra: [({ select }) => select('examinationType'), ({ input }) => input('year')] });
  await ready;
  const file = { name: 'p1.pdf' };
  field('title').value = 'Physics Paper 1 (2024)';
  field('year').value = '2024';
  field('file').files = [file];

  await form.fire('submit');

  assert.equal(received[0][0].year, '2024');
  assert.deepEqual(received[0][1], { file });
});

test('FR-039: Add Premium Guide offers the published papers of the chosen class and subject, to link the one it solves', async () => {
  const { field, ready } = addScreen(bindAddGuide, 'addGuide', { files: ['file', 'preview'], extra: [({ select }) => select('questionPaperId'), ({ input }) => input('price')] });
  await ready;

  assert.deepEqual(options(field('questionPaperId')), ['No linked paper', 'Physics Paper 1 (2024)', 'Biology Paper 2 (2023)']);
  field('subjectId').value = 's-2';
  await field('subjectId').fire('change');
  assert.deepEqual(options(field('questionPaperId')), ['No linked paper', 'Physics Paper 1 (2024)']);
  assert.deepEqual(askedPapers.at(-1), { educationLevelId: '', subjectId: 's-2' });
  field('educationLevelId').value = 'l-3';
  await field('educationLevelId').fire('change');
  assert.deepEqual(options(field('questionPaperId')), ['No linked paper']);
});

test('FR-039, FR-043: Add Premium Guide sends the guide and its free sample', async () => {
  const { form, field, ready, received, alert } = addScreen(bindAddGuide, 'addGuide', { files: ['file', 'preview'], extra: [({ select }) => select('questionPaperId'), ({ input }) => input('price')] });
  await ready;
  const file = { name: 'guide.pdf' };
  const preview = { name: 'sample.pdf' };
  field('title').value = 'Paper 1 worked guide';
  field('file').files = [file];
  field('preview').files = [preview];

  await form.fire('submit');

  assert.deepEqual(received[0][1], { file, preview });
  assert.equal(alert().text, '“Paper 1 worked guide” was submitted for review.');
});

const guideExtras = [({ select }) => select('questionPaperId'), ({ input }) => input('price')];

test('a chosen paper stays chosen when the list is filled again and still offers it, and only then', async () => {
  const { field, ready } = addScreen(bindAddGuide, 'addGuide', { files: ['file', 'preview'], extra: guideExtras });
  await ready;
  field('questionPaperId').value = 'p-1';

  field('educationLevelId').value = 'l-4';
  await field('educationLevelId').fire('change');
  assert.equal(field('questionPaperId').value, 'p-1');

  field('subjectId').value = 's-1';
  await field('subjectId').fire('change');
  assert.equal(field('questionPaperId').value, '');
});

test('when answers arrive out of order, the list shows the answer to the latest choice', async () => {
  const waiting = [];
  const slow = { ...catalogue, papers: filters => new Promise(resolve => waiting.push(() => resolve(catalogue.papers(filters)))) };
  const asked = async count => { while (waiting.length < count) await new Promise(resolve => setImmediate(resolve)); };
  const { field, ready } = addScreen(bindAddGuide, 'addGuide', { files: ['file', 'preview'], extra: guideExtras, curriculum: slow });
  await asked(1);
  waiting.shift()();
  await ready;

  field('educationLevelId').value = 'l-4';
  const byClass = field('educationLevelId').fire('change');
  field('subjectId').value = 's-2';
  const bySubject = field('subjectId').fire('change');
  await asked(2);
  waiting.pop()(); // the answer for the subject, the latest choice, comes first
  waiting.pop()(); // the answer for the class alone comes last
  await Promise.all([byClass, bySubject]);

  assert.deepEqual(options(field('questionPaperId')), ['No linked paper', 'Physics Paper 1 (2024)']);
});

// ---- Editing (FR-049, FR-051, SRS 14.2, 16.2) ----

const storedLesson = (changes = {}) => ({
  kind: 'lessons', id: 'l-1', type: 'LESSON', title: 'Refraction', status: 'PUBLISHED', statusLabel: 'Published', paper: null,
  fields: { title: 'Refraction', description: 'Light bends', educationLevelId: 'l-4', subjectId: 's-2', topicId: 't-2', origin: 'TEACHER_CREATED', attribution: 'RONSM teachers', price: '' },
  ...changes,
});
const storedGuide = (changes = {}) => storedLesson({
  kind: 'premium-guides', id: 'g-1', type: 'PREMIUM_GUIDE', title: 'Paper 1 guide', paper: 'Physics Paper 1 (2024)',
  fields: { ...storedLesson().fields, title: 'Paper 1 guide', topicId: '', price: '15000' }, ...changes,
});

/** An edit page; review.item answers with each of 'items' in turn, then keeps the last. */
function editScreen(items, { save = async (item, fields) => ({ title: fields.title.trim(), submitted: fields.then === 'submit' }), guide = false } = {}) {
  const saved = [];
  const answers = [...items];
  const review = {
    item: async () => {
      const next = answers.length > 1 ? answers.shift() : answers[0];
      if (next instanceof Error) throw next;
      return next;
    },
  };
  const authoring = { saveEdits: async (item, fields) => { saved.push([item, fields]); return save(item, fields); } };
  const select = name => el('select', { name });
  const input = name => el('input', { name });
  const form = el('form', { 'data-form': 'edit' },
    input('title'), el('textarea', { name: 'description' }), select('educationLevelId'), select('subjectId'), select('topicId'),
    ...(guide ? [input('price')] : []), select('origin'), input('attribution'),
    el('div', { 'data-part': 'then' }, select('then')), el('button', { type: 'submit' }));
  const view = el('div', {}, el('span', { 'data-edit': 'title' }), el('span', { 'data-edit': 'status' }), el('span', { 'data-edit': 'paper' }), el('p', { 'data-edit': 'note', hidden: '' }), form);
  const document = fakeDocument(view);
  const ready = bindEditForm(view, { review, authoring, catalogue, kind: guide ? 'premium-guides' : 'lessons', id: guide ? 'g-1' : 'l-1', document });
  return {
    view, form, ready, saved,
    field: name => form.querySelector(`[name=${name}]`),
    shown: name => view.querySelector(`[data-edit=${name}]`),
    part: name => view.querySelector(`[data-part=${name}]`),
    alert: () => form.querySelector('[role=alert]'),
  };
}

test('FR-051: the form starts from the item as stored: its details, class, subject, topic, origin and attribution', async () => {
  const { ready, field, shown } = editScreen([storedLesson()]);
  await ready;

  const values = ['title', 'description', 'educationLevelId', 'subjectId', 'topicId', 'origin', 'attribution'].map(name => field(name).value);
  assert.deepEqual(values, ['Refraction', 'Light bends', 'l-4', 's-2', 't-2', 'TEACHER_CREATED', 'RONSM teachers']);
  assert.deepEqual(options(field('topicId')), ['Choose a topic', 'Light'], 'a lesson needs a topic');
  assert.equal(shown('title').text, 'Refraction');
  assert.equal(shown('status').text, 'Published');
});

test('FR-039, FR-049: a guide shows the paper it solves, and its price to change', async () => {
  const { ready, field, shown } = editScreen([storedGuide()], { guide: true });
  await ready;

  assert.equal(field('price').value, '15000');
  assert.equal(shown('paper').text, 'Physics Paper 1 (2024)');
  assert.equal(options(field('topicId'))[0], 'No topic');
});

test('SRS 14.2: only a draft offers to be submitted for review after saving', async () => {
  const published = editScreen([storedLesson()]);
  await published.ready;
  assert.equal(published.part('then').hidden, true);
  assert.equal(published.field('then').disabled, true);

  const draft = editScreen([storedLesson({ status: 'DRAFT', statusLabel: 'Draft' })]);
  await draft.ready;
  assert.equal(draft.part('then').hidden, false);
  assert.equal(draft.field('then').disabled, false);
});

test('archived content is read-only', async () => {
  const { ready, form, shown } = editScreen([storedLesson({ status: 'ARCHIVED', statusLabel: 'Archived' })]);
  await ready;

  assert.equal(form.hidden, true);
  assert.equal(shown('note').hidden, false);
  assert.equal(shown('note').text, 'Archived content is read-only.');
});

test('FR-051: saving sends the fields, then shows the item as it now is', async () => {
  const { ready, form, field, saved, shown, alert } = editScreen([storedLesson(), storedLesson({ title: 'Refraction of light' })]);
  await ready;
  field('title').value = 'Refraction of light';

  await form.fire('submit');

  assert.equal(saved[0][0].id, 'l-1');
  assert.equal(saved[0][1].title, 'Refraction of light');
  assert.equal(saved[0][1].topicId, 't-2');
  assert.equal(alert().text, '“Refraction of light” was saved.');
  assert.equal(shown('title').text, 'Refraction of light');
});

test('SRS 14.2: a draft saved and submitted for review says so, and offers no second submission', async () => {
  const { ready, form, field, part, shown, alert } = editScreen([storedLesson({ status: 'DRAFT', statusLabel: 'Draft' }), storedLesson({ status: 'SUBMITTED_FOR_REVIEW', statusLabel: 'Submitted for review' })]);
  await ready;
  field('then').value = 'submit';

  await form.fire('submit');

  assert.equal(alert().text, '“Refraction” was saved and submitted for review.');
  assert.equal(shown('status').text, 'Submitted for review');
  assert.equal(part('then').hidden, true);
});

test('a refusal is shown in the form', async () => {
  const { ready, form, alert } = editScreen([storedLesson()], { save: async () => { throw apiError(409, 'Cannot edit: archived resources are read-only'); } });
  await ready;

  await form.fire('submit');

  assert.equal(alert().text, 'Cannot edit: archived resources are read-only');
});

test('an unknown item is not available, and a refusal to read it is shown', async () => {
  const unknown = editScreen([apiError(404, 'No resource')]);
  await unknown.ready;
  assert.ok(unknown.view.text.startsWith('This item is not available'), unknown.view.text);

  const refused = editScreen([apiError(403, 'Only administrators manage content')]);
  await refused.ready;
  assert.equal(refused.view.text, 'Only administrators manage content');
});

test('A-52, A-53: Add New Lesson asks no price, since a lesson pass opens premium lessons; Add Premium Guide says a guide costs UGX 2,000 unless priced', async () => {
  const { readFileSync } = await import('node:fs');
  const page = name => readFileSync(new URL(`../../src/content/pages/${name}`, import.meta.url), 'utf8');
  const lesson = page('admin-add-lesson/AddNewLesson.html');
  const guide = page('admin-add-guide/AddPremiumGuide.html');

  assert.doesNotMatch(lesson, /name="price"/);
  assert.match(lesson, /A premium lesson opens with a lesson pass/);
  assert.match(guide, /name="price"[^>]*placeholder="2000"/);
  assert.match(guide, /Leave it empty for the standard price of UGX 2,000/);
});
