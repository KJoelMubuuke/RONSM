// The privacy policy gives an address anyone can write to, signed in or not (Uganda's Data Protection and Privacy
// Act 2019: people must be able to reach whoever holds their data, and parents may act for a child).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const policy = readFileSync(join(resolve(dirname(fileURLToPath(import.meta.url)), '..'),
  'src/platform/pages/privacy-terms/PrivacyAndTerms.html'), 'utf8');
const contact = policy.slice(policy.indexOf('id="contact"'));

test('the privacy policy can be answered by email without an account', () => {
  assert.match(contact, /href="mailto:ronsmm\.edu@gmail\.com"/);
  assert.match(contact, /not signed in|without an account/i);
});
