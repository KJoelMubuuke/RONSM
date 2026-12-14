import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindSaveButton } from '../../src/content/ui/save-button.js';
import { el } from '../dom.js';
import { apiError } from '../fakes.js';

function page(saving) {
  const label = el('span', { 'data-part': 'label' });
  const button = el('button', { 'data-action': 'save' }, el('span', { 'aria-hidden': 'true' }), label);
  const view = el('main', { 'data-view': 'material' }, button);
  return { button, label, bind: () => bindSaveButton(view, { saving, kind: 'materials', id: 'mat-1' }) };
}

const savingThat = (saved, calls = []) => ({
  isSaved: async (...args) => { calls.push(['isSaved', ...args]); if (saved instanceof Error) throw saved; return saved; },
  toggle: async (...args) => { calls.push(['toggle', ...args]); return !args[2]; },
});

test('the button says whether the resource is saved (FR-016, FR-026)', async () => {
  const unsaved = page(savingThat(false));
  const saved = page(savingThat(true));

  await unsaved.bind();
  await saved.bind();

  assert.deepEqual([unsaved.label.text, unsaved.button.getAttribute('aria-pressed')], ['Save for Later', 'false']);
  assert.deepEqual([saved.label.text, saved.button.getAttribute('aria-pressed')], ['Saved', 'true']);
});

test('pressing it saves the resource, and pressing again unsaves it (FR-016, FR-026, FR-063)', async () => {
  const calls = [];
  const screen = page(savingThat(false, calls));
  await screen.bind();

  await screen.button.fire('click');
  assert.deepEqual([screen.label.text, screen.button.getAttribute('aria-pressed')], ['Saved', 'true']);
  await screen.button.fire('click');

  assert.deepEqual(calls.slice(1), [['toggle', 'materials', 'mat-1', false], ['toggle', 'materials', 'mat-1', true]]);
  assert.equal(screen.label.text, 'Save for Later');
});

test('when the saved list cannot be read, the button is hidden rather than wrong', async () => {
  const screen = page(savingThat(apiError(403)));

  await screen.bind();

  assert.equal(screen.button.hidden, true);
});
