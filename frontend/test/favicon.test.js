// The site's icon: browsers show it in tabs, bookmarks and history, and iPhones use it on the home screen.
// One drawing (shared/ui/favicon.svg) stays sharp at every size; favicon.ico and the home-screen PNG are made
// from it for browsers that cannot use a drawing.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, readdirSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const SRC = resolve(dirname(fileURLToPath(import.meta.url)), '..', 'src');
const pages = readdirSync(SRC, { recursive: true }).filter(path => path.endsWith('.html')).map(path => join(SRC, path));

const ICONS = [
  { tag: /<link rel="icon" href="([^"]+)" type="image\/svg\+xml">/, file: 'shared/ui/favicon.svg' },
  { tag: /<link rel="icon" href="([^"]+)" sizes="32x32">/, file: 'favicon.ico' },
  { tag: /<link rel="apple-touch-icon" href="([^"]+)">/, file: 'shared/ui/apple-touch-icon.png' },
];

test('every screen names the site icon, and each icon it names is there', () => {
  assert.equal(pages.length, 70);
  for (const page of pages) {
    const html = readFileSync(page, 'utf8');
    for (const { tag, file } of ICONS) {
      const found = html.match(tag);
      assert.ok(found, `${page} names ${file}`);
      assert.equal(resolve(dirname(page), found[1]), join(SRC, file), page);
    }
  }
});

test('browsers that ask for /favicon.ico without being told find it, in the sizes tabs and shortcuts use', () => {
  const ico = readFileSync(join(SRC, 'favicon.ico'));
  assert.equal(ico.readUInt16LE(0), 0);
  assert.equal(ico.readUInt16LE(2), 1, 'an icon file');
  const sizes = Array.from({ length: ico.readUInt16LE(4) }, (_, i) => ico[6 + 16 * i] || 256).sort((a, b) => a - b);
  assert.deepEqual(sizes, [16, 32, 48]);
});

test('the icon is a drawing with nothing from outside, so it stays sharp and shows offline', () => {
  const svg = readFileSync(join(SRC, 'shared/ui/favicon.svg'), 'utf8');
  assert.match(svg, /^<svg xmlns="http:\/\/www\.w3\.org\/2000\/svg" viewBox="0 0 64 64">/);
  assert.match(svg, /<title>RONSM<\/title>/);
  assert.doesNotMatch(svg, /href|<script|<image|url\(/);
});

test('the home-screen icon is the 180-pixel square iPhones ask for', () => {
  const png = readFileSync(join(SRC, 'shared/ui/apple-touch-icon.png'));
  assert.equal(png.toString('latin1', 1, 4), 'PNG');
  assert.deepEqual([png.readUInt32BE(16), png.readUInt32BE(20)], [180, 180]);
});
