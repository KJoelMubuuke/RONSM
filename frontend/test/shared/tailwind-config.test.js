// The design system script that every screen loads before Tailwind (src/shared/ui/tailwind-config.js).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import vm from 'node:vm';

const script = readFileSync(new URL('../../src/shared/ui/tailwind-config.js', import.meta.url), 'utf8');

test('the hidden attribute always hides, even an element with a display class such as flex', () => {
  const added = [];
  const document = { createElement: tag => ({ tag, textContent: '' }), head: { append: element => added.push(element) } };

  vm.runInNewContext(script, { document });

  assert.equal(added.length, 1);
  assert.equal(added[0].tag, 'style');
  assert.equal(added[0].textContent, '[hidden] { display: none !important; }');
});

test('the colours of the design system are given to Tailwind', () => {
  const context = { document: { createElement: () => ({}), head: { append: () => {} } } };

  vm.runInNewContext(script, context);

  assert.equal(context.tailwind.config.theme.extend.colors.primary, '#173B70');
});
