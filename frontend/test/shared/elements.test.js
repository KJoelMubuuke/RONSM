import { test } from 'node:test';
import assert from 'node:assert/strict';
import { address, found } from '../../src/shared/ui/elements.js';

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
