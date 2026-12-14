import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindHelpAndSupport, bindSupportQueue } from '../../src/support/ui/support-screens.js';
import { el, fakeDocument } from '../dom.js';

const mine = { id: 'r-1', ref: '#6F1C2A10', categoryName: 'Payment problem', statusName: 'Resolved', submitted: '14 Dec 2026', message: 'Still locked', resolution: 'Unlocked now.' };

function helpPage(support, guideId = null) {
  const category = el('select', { name: 'category' });
  const message = el('textarea', { name: 'message', value: 'Still locked' });
  const form = el('form', { 'data-form': 'support-request' }, category, message, el('button', { type: 'submit' }));
  const view = el('main', { 'data-view': 'help' }, form, el('div', { 'data-list': 'my-requests' }));
  return { view, form, category, list: () => view.querySelector('[data-list=my-requests]'), bind: () => bindHelpAndSupport(view, { support, guideId, document: fakeDocument(view) }) };
}

test('FR-071: the form offers the categories, sends the request and shows it among the student\'s requests', async () => {
  const sent = [];
  let requests = [];
  const categories = [{ value: 'PAYMENT_PROBLEM', name: 'Payment problem' }, { value: 'GENERAL', name: 'General question' }];
  const page = helpPage({ categoriesFor: () => categories, submit: async values => { sent.push(values); requests = [mine]; }, mine: async () => requests });
  await page.bind();
  assert.deepEqual(page.category.children.map(option => option.getAttribute('value')), ['PAYMENT_PROBLEM', 'GENERAL']);
  assert.match(page.list().text, /No requests yet/);

  page.category.value = 'PAYMENT_PROBLEM';
  await page.form.fire('submit');

  assert.deepEqual(sent, [{ category: 'PAYMENT_PROBLEM', message: 'Still locked', guideId: null }]);
  assert.match(page.list().text, /#6F1C2A10.*Payment problem.*Resolved.*Unlocked now\./);
});

function queuePage(support, kind) {
  const view = el('main', { 'data-view': 'support-queue', 'data-queue': kind }, el('div', { 'data-list': 'requests' }));
  return { view, list: () => view.querySelector('[data-list=requests]'), bind: () => bindSupportQueue(view, { support, kind, document: fakeDocument(view) }) };
}

test('FR-072, SRS 14.1: each open request shows who sent it and what, and is resolved with a note', async () => {
  const resolved = [];
  let open = [{ ...mine, statusName: 'Open', resolution: null, from: 'Amina' }];
  const page = queuePage({ queue: async () => open, resolve: async (...args) => { resolved.push(args); open = []; } }, 'support');
  await page.bind();
  const [item] = page.list().children;
  assert.match(item.text, /#6F1C2A10.*Amina.*Payment problem.*Still locked/);

  const form = item.querySelector('form');
  form.querySelector('[name=note]').value = 'Unlocked now.';
  await form.fire('submit');

  assert.deepEqual(resolved, [['r-1', 'Unlocked now.']]);
  assert.match(page.list().text, /Nothing waiting/);
});

test('FR-052: opened from a guide, the form offers that guide\'s error report and sends it with the guide', async () => {
  const sent = [];
  const asked = [];
  const page = helpPage({ categoriesFor: id => { asked.push(id); return [{ value: 'GUIDE_ERROR', name: 'Guide error' }]; }, submit: async values => { sent.push(values); }, mine: async () => [] }, 'gui-1');
  await page.bind();

  page.category.value = 'GUIDE_ERROR';
  await page.form.fire('submit');

  assert.deepEqual([asked, sent[0].guideId], [['gui-1'], 'gui-1']);
});
