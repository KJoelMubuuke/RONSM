// The Add Academic Material screen (FR-027, FR-049, SRS 9.3, 16.1): the curriculum to classify it, the file, the
// access and price, the origin and its attribution; sending it uploads the file and submits the material for review.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindAddMaterial } from '../../src/content/ui/authoring-screens.js';
import { el, fakeDocument } from '../dom.js';
import { apiError } from '../fakes.js';

const levels = [{ id: 'l-3', code: 'S3', name: 'Senior 3' }, { id: 'l-4', code: 'S4', name: 'Senior 4' }];
const subjects = [{ id: 's-1', name: 'Biology' }, { id: 's-2', name: 'Physics' }];
const catalogue = {
  choices: async () => ({ levels, subjects, levelId: '' }),
  topicsOf: async subjectId => (subjectId === 's-2' ? [{ id: 't-2', subjectId, name: 'Light' }] : []),
};
const options = select => select.querySelectorAll('option').map(option => option.text);

function addScreen(answer = async (fields, file) => ({ id: 'm-1', title: fields.title.trim() })) {
  const received = [];
  const authoring = { addMaterial: async (fields, file) => { received.push([fields, file]); return answer(fields, file); } };
  const select = name => el('select', { name });
  const input = (name, attributes = {}) => el('input', { name, ...attributes });
  const form = el('form', { 'data-form': 'add-material' },
    select('materialType'), input('title'), el('textarea', { name: 'description' }),
    select('educationLevelId'), select('subjectId'), select('topicId'), input('file', { type: 'file' }),
    select('access'), el('div', { 'data-part': 'price', hidden: '' }, input('price')),
    select('origin'), input('attribution'), el('button', { type: 'submit' }));
  const document = fakeDocument(form);
  const ready = bindAddMaterial(form, { authoring, catalogue, document });
  const field = name => form.querySelector(`[name=${name}]`);
  return { form, field, ready, received, alert: () => form.querySelector('[role=alert]') };
}

test('FR-027: the form offers the curriculum\'s classes and subjects, and the chosen subject\'s topics', async () => {
  const { field, ready } = addScreen();
  await ready;

  assert.deepEqual(options(field('educationLevelId')), ['Choose a class', 'Senior 3 (S3)', 'Senior 4 (S4)']);
  assert.deepEqual(options(field('subjectId')), ['Choose a subject', 'Biology', 'Physics']);
  field('subjectId').value = 's-2';
  await field('subjectId').fire('change');
  assert.deepEqual(options(field('topicId')), ['No topic', 'Light']);
});

test('FR-049: the price is asked for only when the material is premium', async () => {
  const { form, field, ready } = addScreen();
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
  const { form, field, ready, received, alert } = addScreen();
  await ready;
  const file = { name: 'sheet.pdf', type: 'application/pdf', size: 1200 };
  field('title').value = 'Optics formula sheet';
  field('file').files = [file];

  await form.fire('submit');

  assert.equal(received.length, 1);
  assert.equal(received[0][0].title, 'Optics formula sheet');
  assert.equal(received[0][1], file);
  assert.equal(alert().text, '“Optics formula sheet” was submitted for review.');
});

test('a refusal is shown in the form', async () => {
  const { form, ready, alert } = addScreen(async () => { throw apiError(400, 'A title is required'); });
  await ready;

  await form.fire('submit');

  assert.equal(alert().text, 'A title is required');
});
