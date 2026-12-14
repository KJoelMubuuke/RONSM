import { test } from 'node:test';
import assert from 'node:assert/strict';
import { accessBadge, address, found, showCards } from '../../src/shared/ui/elements.js';
import { el, fakeDocument } from '../dom.js';

test('an address leaves out the empty parts of its query', () => {
  assert.equal(address('/a.html', { kind: 'premium-guides', id: 'g/1', empty: '' }), '/a.html?kind=premium-guides&id=g%2F1');
  assert.equal(address('/a.html', {}), '/a.html');
});

test('found is null for what the API cannot find or a malformed link, and passes other failures on', async () => {
  assert.equal(await found(async () => { throw Object.assign(new Error('gone'), { status: 404 }); }), null);
  assert.equal(await found(async () => { throw Object.assign(new Error('bad id'), { status: 400 }); }), null);
  await assert.rejects(found(async () => { throw Object.assign(new Error('refused'), { status: 403 }); }), /refused/);
  assert.equal(await found(async () => 'item'), 'item');
});

test('a free resource has a green FREE badge, a premium one a blue PREMIUM badge with a lock (FR-020, FR-028)', () => {
  const document = fakeDocument();

  const free = accessBadge(document, 'FREE');
  const premium = accessBadge(document, 'PREMIUM');

  assert.equal(free.text, 'FREE');
  assert.match(free.className, /bg-primary-green/);
  assert.equal(premium.text, 'lockPREMIUM');
  assert.match(premium.className, /bg-primary /);
});

test('a list shows one card per item, or says there is none', () => {
  const document = fakeDocument();
  const list = el('div');

  showCards(list, document, ['a', 'b'], (doc, item) => el('article', {}, item), 'Nothing yet.');
  assert.deepEqual(list.children.map(card => card.text), ['a', 'b']);

  showCards(list, document, [], (doc, item) => el('article', {}, item), 'Nothing yet.');
  assert.equal(list.text, 'Nothing yet.');
});
