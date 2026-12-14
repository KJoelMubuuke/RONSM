import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindNotifications } from '../../src/notifications/ui/notification-screens.js';
import { el, fakeDocument } from '../dom.js';

const notice = (changes = {}) => ({ id: 'n-1', categoryName: 'Purchase', title: 'Guide unlocked', body: 'Worked answers is yours.', day: '14 Dec 2026', read: false, ...changes });

function page(notifications) {
  const optIn = el('input', { name: 'newContentAlerts', type: 'checkbox' });
  const view = el('main', { 'data-view': 'notifications' }, optIn, el('div', { 'data-list': 'notifications' }));
  return { view, optIn, list: () => view.querySelector('[data-list=notifications]'), bind: () => bindNotifications(view, { notifications, document: fakeDocument(view) }) };
}

test('SRS 6.9: each notification shows its kind, title, text and day; an unread one is marked read from here', async () => {
  const marked = [];
  let inbox = [notice()];
  const screen = page({ inbox: async () => inbox, markRead: async id => { marked.push(id); inbox = [notice({ read: true })]; }, newContentAlerts: async () => false, setNewContentAlerts: async () => {} });
  await screen.bind();
  const [item] = screen.list().children;
  assert.match(item.text, /Purchase • Unread.*Guide unlocked.*Worked answers is yours\..*14 Dec 2026/);

  await item.querySelector('[data-action=read]').fire('click');

  assert.deepEqual(marked, ['n-1']);
  assert.equal(screen.list().children[0].querySelector('[data-action=read]'), null);
});

test('SRS 6.9: the opt-in for new-content alerts shows its state and is changed from here; an empty inbox says so', async () => {
  const set = [];
  const screen = page({ inbox: async () => [], markRead: async () => {}, newContentAlerts: async () => true, setNewContentAlerts: async value => { set.push(value); } });
  await screen.bind();
  assert.equal(screen.optIn.checked, true);
  assert.match(screen.list().text, /No notifications yet/);

  screen.optIn.checked = false;
  await screen.optIn.fire('change');

  assert.deepEqual(set, [false]);
});
