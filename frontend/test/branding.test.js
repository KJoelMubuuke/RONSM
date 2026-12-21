// The RONSM logo is readable on every screen, phones first, and students are never shown the way in for staff.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, readdirSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const SRC = join(resolve(dirname(fileURLToPath(import.meta.url)), '..'), 'src');
const pages = readdirSync(SRC, { recursive: true }).filter(file => file.endsWith('.html'))
  .map(file => ({ name: file, html: readFileSync(join(SRC, file), 'utf8') }));
const page = name => pages.find(each => each.name.endsWith(name)).html;
const logoOf = html => html.match(/<img[^>]*ronsm-logo\.png[^>]*>/)?.[0] ?? '';

// the smallest height a logo has, on phones, in Tailwind's units of 4px
const heightOnPhones = logo => Number(logo.match(/[" ]h-(\d+)[ "]/)?.[1]);

test('the screens students open without signing in show no way in for staff', () => {
  for (const name of ['StudentLogin.html', 'StudentRegistration.html', 'ForgotPassword.html', 'ResetPassword.html']) {
    assert.doesNotMatch(page(name), /AdminLogin\.html|Administrative|Staff/i, name);
  }
});

test('the logo is large on the sign-in and sign-up screens, on phones too', () => {
  for (const name of ['StudentLogin.html', 'StudentRegistration.html', 'StudentProfileSetup.html', 'ForgotPassword.html',
    'ResetPassword.html', 'AdminLogin.html']) {
    assert.ok(heightOnPhones(logoOf(page(name))) >= 28, `${name}: ${logoOf(page(name))}`);
  }
});

test('the sign-in and sign-up screens are as tall as the phone, with no empty gap above the form', () => {
  for (const { name, html } of pages.filter(each => /mix-blend-multiply/.test(logoOf(each.html)))) {
    assert.doesNotMatch(html, /min-h-\[1024px\]/, name);
    assert.match(html, /min-h-screen/, name);
  }
});

test('the logo in the top bar of every other screen is at least 64px high, and the bar has room for it', () => {
  const withBar = pages.filter(({ html }) => /<header class="sticky/.test(html));
  assert.ok(withBar.length > 60, `found ${withBar.length} screens with a top bar`);
  for (const { name, html } of withBar) {
    const bar = Number(html.match(/<header class="sticky[^"]* h-(\d+) /)[1]);
    const logo = heightOnPhones(logoOf(html));
    assert.ok(logo >= 16, `${name}: logo h-${logo}`);
    assert.ok(bar > logo, `${name}: bar h-${bar}, logo h-${logo}`);
  }
});

test('the logo file has no empty border, which would make the logo look smaller than its height', () => {
  const png = readFileSync(join(SRC, 'shared', 'ui', 'ronsm-logo.png'));
  const [width, height] = [png.readUInt32BE(16), png.readUInt32BE(20)];
  assert.ok(height <= 170 && width <= 215, `${width}x${height}`);
});
