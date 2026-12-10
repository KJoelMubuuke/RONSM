// The curriculum screens: each binder takes the page's elements and the use cases, so it is tested with fakes.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindSubjects, bindTopics } from '../../src/curriculum/ui/curriculum-screens.js';
import { el, fakeDocument } from '../dom.js';
import { apiError } from '../fakes.js';

const input = (name, value = '') => el('input', { name, value });
const form = (...fields) => el('form', {}, ...fields, el('button', { type: 'submit' }));

/** A curriculum whose lists change as the screen changes them, recording each change. */
function fakeCurriculum() {
  const subjects = [{ id: 's-1', name: '<b>Biology</b>' }, { id: 's-2', name: 'Physics' }];
  const topics = [{ id: 't-1', subjectId: 's-2', name: 'Waves', subjectName: 'Physics' }];
  const changes = [];
  const curriculum = {
    subjects: async () => subjects.map(subject => ({ ...subject })),
    topics: async () => topics.map(topic => ({ ...topic })),
    addSubject: async name => { changes.push(['addSubject', name]); subjects.push({ id: 's-3', name }); },
    renameSubject: async (id, name) => { changes.push(['renameSubject', id, name]); subjects.find(s => s.id === id).name = name; },
    addTopic: async (subjectId, name) => { changes.push(['addTopic', subjectId, name]); topics.push({ id: 't-2', subjectId, name, subjectName: 'Physics' }); },
    renameTopic: async (id, name) => { changes.push(['renameTopic', id, name]); topics.find(t => t.id === id).name = name; },
  };
  return { curriculum, changes };
}

const answering = (...answers) => { const asked = []; return { asked, prompt: (text, value) => { asked.push([text, value]); return answers.shift(); } }; };
const names = list => list.querySelectorAll('h2').map(h => h.text);

function subjectsScreen(curriculum, dialogs = {}) {
  const list = el('div', { 'data-list': 'subjects' });
  const add = form(input('name'));
  const page = el('main', {}, add, list);
  const document = fakeDocument(page);
  const ready = bindSubjects({ list, form: add }, { curriculum, prompt: () => null, alert: () => {}, ...dialogs, document });
  return { list, add, ready };
}

test('SRS 5.2: administrators see every subject of the curriculum, as text', async () => {
  const { list, ready } = subjectsScreen(fakeCurriculum().curriculum);
  await ready;

  assert.deepEqual(names(list), ['<b>Biology</b>', 'Physics']);
});

test('FR-027: adding a subject saves it and shows it in the list', async () => {
  const { curriculum, changes } = fakeCurriculum();
  const { list, add, ready } = subjectsScreen(curriculum);
  await ready;

  add.querySelector('[name=name]').value = 'Art';
  await add.fire('submit');

  assert.deepEqual(changes, [['addSubject', 'Art']]);
  assert.deepEqual(names(list), ['<b>Biology</b>', 'Physics', 'Art']);
  assert.equal(add.querySelector('[name=name]').value, '');
});

test('FR-027: a subject that is refused stays out of the list, and the form says why', async () => {
  const { curriculum } = fakeCurriculum();
  curriculum.addSubject = async () => { throw apiError(409, 'A subject named Physics already exists'); };
  const { list, add, ready } = subjectsScreen(curriculum);
  await ready;

  add.querySelector('[name=name]').value = 'physics';
  await add.fire('submit');

  assert.equal(add.querySelector('[role=alert]').textContent, 'A subject named Physics already exists');
  assert.deepEqual(names(list), ['<b>Biology</b>', 'Physics']);
});

test('FR-027: renaming a subject asks for the new name, and cancelling changes nothing', async () => {
  const { curriculum, changes } = fakeCurriculum();
  const { asked, prompt } = answering('Human Biology', null);
  const { list, ready } = subjectsScreen(curriculum, { prompt });
  await ready;

  await list.querySelectorAll('[data-action=rename]')[0].fire('click');
  await list.querySelectorAll('[data-action=rename]')[1].fire('click');

  assert.deepEqual(asked, [['New name for <b>Biology</b>', '<b>Biology</b>'], ['New name for Physics', 'Physics']]);
  assert.deepEqual(changes, [['renameSubject', 's-1', 'Human Biology']]);
  assert.deepEqual(names(list), ['Human Biology', 'Physics']);
});

test('FR-027: a refused rename says why', async () => {
  const { curriculum } = fakeCurriculum();
  curriculum.renameSubject = async () => { throw apiError(403, 'Only administrators can change the curriculum'); };
  const alerts = [];
  const { list, ready } = subjectsScreen(curriculum, { prompt: () => 'Art', alert: text => alerts.push(text) });
  await ready;

  await list.querySelector('[data-action=rename]').fire('click');

  assert.deepEqual(alerts, ['Only administrators can change the curriculum']);
});

function topicsScreen(curriculum, dialogs = {}) {
  const list = el('tbody', { 'data-list': 'topics' });
  const add = form(el('select', { name: 'subjectId' }), input('name'));
  const page = el('main', {}, add, list);
  const document = fakeDocument(page);
  const ready = bindTopics({ list, form: add }, { curriculum, prompt: () => null, alert: () => {}, ...dialogs, document });
  return { list, add, ready };
}

const rows = list => list.querySelectorAll('tr').map(row => row.querySelectorAll('td').map(cell => cell.text));

test('SRS 5.3: administrators see every topic with its subject, and can add to any subject', async () => {
  const { list, add, ready } = topicsScreen(fakeCurriculum().curriculum);
  await ready;

  assert.deepEqual(rows(list), [['Waves', 'Physics', 'Rename']]);
  assert.deepEqual(add.querySelector('[name=subjectId]').children.map(o => [o.value, o.text]), [['s-1', '<b>Biology</b>'], ['s-2', 'Physics']]);
});

test('FR-027: adding a topic saves it under the chosen subject', async () => {
  const { curriculum, changes } = fakeCurriculum();
  const { list, add, ready } = topicsScreen(curriculum);
  await ready;

  add.querySelector('[name=subjectId]').value = 's-2';
  add.querySelector('[name=name]').value = 'Electricity';
  await add.fire('submit');

  assert.deepEqual(changes, [['addTopic', 's-2', 'Electricity']]);
  assert.deepEqual(rows(list), [['Waves', 'Physics', 'Rename'], ['Electricity', 'Physics', 'Rename']]);
  assert.equal(add.querySelector('[name=name]').value, '');
});

test('FR-027: renaming a topic asks for the new name', async () => {
  const { curriculum, changes } = fakeCurriculum();
  const { list, ready } = topicsScreen(curriculum, { prompt: () => 'Sound' });
  await ready;

  await list.querySelector('[data-action=rename]').fire('click');

  assert.deepEqual(changes, [['renameTopic', 't-1', 'Sound']]);
  assert.deepEqual(rows(list), [['Sound', 'Physics', 'Rename']]);
});

test('SRS 5.3: a curriculum without topics says so', async () => {
  const { curriculum } = fakeCurriculum();
  curriculum.topics = async () => [];
  const { list, ready } = topicsScreen(curriculum);
  await ready;

  assert.deepEqual(rows(list), [['No topic yet. Add the first one above.']]);
});
