// The frontend keeps the backend's rules (docs/architecture.md): one folder per business module, and
// dependencies that point inwards. ui -> application -> ports; the HTTP adapter sits outside.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, readdirSync, existsSync } from 'node:fs';
import { dirname, join, relative, resolve, sep } from 'node:path';
import { fileURLToPath } from 'node:url';

const FRONTEND = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const SRC = join(FRONTEND, 'src');
const MODULES = ['accounts', 'commerce', 'content', 'curriculum', 'learning', 'notifications', 'platform', 'support'];

function filesUnder(dir, ending) {
  if (!existsSync(dir)) return [];
  return readdirSync(dir, { withFileTypes: true }).flatMap(entry => {
    const path = join(dir, entry.name);
    return entry.isDirectory() ? filesUnder(path, ending) : path.endsWith(ending) ? [path] : [];
  });
}

const scripts = filesUnder(SRC, '.js');
const pages = filesUnder(SRC, '.html');
const where = file => relative(SRC, file).split(sep);   // ['accounts', 'application', 'profile.js']

function importsOf(file) {
  const code = readFileSync(file, 'utf8').replace(/\/\*[\s\S]*?\*\//g, '').replace(/^\s*\/\/.*$/gm, '');
  const found = [...code.matchAll(/(?:^|\s)(?:import|export)\s[^'"`;]*?from\s*['"]([^'"]+)['"]|import\s*\(\s*['"]([^'"]+)['"]\s*\)|^import\s+['"]([^'"]+)['"]/gm)];
  return found.map(m => m[1] ?? m[2] ?? m[3]).map(path => {
    assert.ok(path.startsWith('.'), `${relative(SRC, file)} imports ${path}: only relative imports, no packages`);
    return where(resolve(dirname(file), path));
  });
}

test('the source has one folder per business module and a shared folder, nothing else', () => {
  const folders = readdirSync(SRC, { withFileTypes: true }).filter(e => e.isDirectory()).map(e => e.name)
    .filter(name => name !== '.well-known').sort();
  assert.deepEqual(folders, [...MODULES, 'shared'].sort());
});

test('.well-known holds no code, only the link Android checks before opening the app full screen (A-51)', () => {
  assert.deepEqual(readdirSync(join(SRC, '.well-known')), ['assetlinks.json']);
});

test('modules do not import each other; what they share is in shared/', () => {
  for (const file of scripts) {
    const [module] = where(file);
    if (module === 'shared') continue;
    for (const [target] of importsOf(file)) {
      assert.ok(target === module || target === 'shared', `${relative(SRC, file)} imports from module ${target}`);
    }
  }
});

test('shared/ depends on no module, and its core does not depend on its ui', () => {
  for (const file of scripts.filter(f => where(f)[0] === 'shared')) {
    for (const target of importsOf(file)) {
      assert.equal(target[0], 'shared', `${relative(SRC, file)} imports ${target.join('/')}`);
      if (where(file)[1] !== 'ui') assert.notEqual(target[1], 'ui', `${relative(SRC, file)} imports ${target.join('/')}`);
    }
  }
});

test('use cases know nothing of the browser, the screens or HTTP', () => {
  const application = scripts.filter(f => where(f)[1] === 'application');
  assert.ok(application.length > 0, 'found no use cases');
  for (const file of application) {
    for (const target of importsOf(file)) {
      const allowed = (target[0] === where(file)[0] && target[1] === 'application') || ['shared/errors.js', 'shared/format.js'].includes(target.join('/'));
      assert.ok(allowed, `${relative(SRC, file)} imports ${target.join('/')}`);
    }
    const code = readFileSync(file, 'utf8').replace(/\/\/.*$/gm, '');
    for (const name of ['fetch(', 'document', 'window', 'localStorage', 'location']) {
      assert.ok(!code.includes(name), `${relative(SRC, file)} uses ${name}`);
    }
  }
});

test('adapters do not depend on the screens', () => {
  for (const file of scripts.filter(f => where(f)[1] === 'infrastructure')) {
    for (const target of importsOf(file)) {
      assert.ok(target[1] !== 'ui' && target[1] !== 'pages', `${relative(SRC, file)} imports ${target.join('/')}`);
    }
  }
});

test('each screen sits in the pages folder of its module', () => {
  assert.ok(pages.length > 0, 'found no screens');
  for (const page of pages) {
    const [module, pagesFolder, , file, extra] = where(page);
    assert.ok(MODULES.includes(module) && pagesFolder === 'pages' && file && !extra, relative(SRC, page));
  }
});

test('screens hold no inline scripts: behaviour lives in the modules and is tested there', () => {
  for (const page of pages) {
    const html = readFileSync(page, 'utf8');
    for (const tag of html.match(/<script\b[^>]*>/g) ?? []) {
      assert.match(tag, /\ssrc=/, `${relative(SRC, page)} has ${tag}`);
    }
    assert.doesNotMatch(html, /\son[a-z]+\s*=\s*["']/, `${relative(SRC, page)} has an inline event handler`);
  }
});

test('every link, form and script of every screen points at a file that exists', () => {
  for (const page of pages) {
    const html = readFileSync(page, 'utf8');
    for (const [, , target] of html.matchAll(/\s(href|action|src)="([^"]+)"/g)) {
      if (/^(https?:|mailto:|tel:|#|data:)/.test(target)) continue;
      const file = resolve(dirname(page), target.split(/[?#]/)[0]);
      assert.ok(existsSync(file), `${relative(SRC, page)} -> ${target}`);
    }
  }
});

test('forms that the account screens send use POST, so a password never ends up in an address', () => {
  for (const page of pages) {
    for (const [form] of readFileSync(page, 'utf8').matchAll(/<form\b[^>]*\sdata-form=[^>]*>/g)) {
      assert.match(form, /\smethod="post"/, `${relative(SRC, page)}: ${form.slice(0, 60)}`);
    }
  }
});

test('docs/screens.md traces every screen to the SRS, and lists no screen that is not there', () => {
  const doc = readFileSync(join(FRONTEND, 'docs', 'screens.md'), 'utf8');
  const listed = [...doc.matchAll(/\]\((\.\.\/src\/[^)]+\.html)\)/g)].map(m => resolve(FRONTEND, 'docs', m[1])).sort();
  assert.deepEqual(listed.map(f => relative(SRC, f)), pages.map(f => relative(SRC, f)).sort());
  for (const line of doc.split('\n').filter(l => l.includes('../src/'))) {
    assert.match(line, /\b(FR-\d{3}|\d+\.\d+)\b/, `no SRS reference in: ${line}`);
  }
});
