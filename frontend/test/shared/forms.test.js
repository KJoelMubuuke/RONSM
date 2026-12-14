import { test } from 'node:test';
import assert from 'node:assert/strict';
import { fieldsOf } from '../../src/shared/ui/forms.js';
import { el } from '../dom.js';

test('a form gives its named fields, with only the chosen radio button and the ticked boxes', () => {
  const form = el('form', {}, el('input', { name: 'title', value: 'Refraction' }),
    el('input', { type: 'radio', name: 'method', value: 'MOBILE_MONEY' }),
    el('input', { type: 'radio', name: 'method', value: 'CARD', checked: '' }),
    el('input', { type: 'checkbox', name: 'featured', value: 'on' }),
    el('input', { type: 'checkbox', name: 'agreed', value: 'on', checked: '' }));

  assert.deepEqual(fieldsOf(form), { title: 'Refraction', method: 'CARD', agreed: 'on' });
});
