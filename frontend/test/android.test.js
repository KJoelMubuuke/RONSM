// A-51: the Android app is the web app, opened full screen from the live site (a Trusted Web Activity). Android
// shows it without a browser bar only when the app and the site name each other, so these must stay in step.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '..', '..');
const read = path => readFileSync(join(ROOT, path), 'utf8');

const manifest = read('android/app/src/main/AndroidManifest.xml');
const gradle = read('android/app/build.gradle');
const strings = read('android/app/src/main/res/values/strings.xml');
const links = JSON.parse(read('frontend/src/.well-known/assetlinks.json'));
const vercel = JSON.parse(read('frontend/vercel.json'));

const site = new URL(manifest.match(/trusted\.DEFAULT_URL"\s+android:value="([^"]+)"/)[1]);
const applicationId = gradle.match(/applicationId\s+'([^']+)'/)[1];

test('the app opens the live site, where the screens and the API share one address', () => {
  const api = new URL(vercel.rewrites.find(rule => rule.source.startsWith('/api')).destination);
  assert.equal(site.protocol, 'https:');
  assert.equal(site.host, api.host);
  assert.match(manifest, new RegExp(`android:host="${site.host}"`), 'links to the site open in the app');
});

test('the app names the site, and the site names the app with its signing key', () => {
  assert.match(strings, new RegExp(`site\\\\?"\\s*:\\s*\\\\?"https://${site.host}`));
  const [statement] = links;
  assert.deepEqual(statement.relation, ['delegate_permission/common.handle_all_urls']);
  assert.equal(statement.target.package_name, applicationId);
  assert.ok(statement.target.sha256_cert_fingerprints.length > 0);
  for (const fingerprint of statement.target.sha256_cert_fingerprints) {
    assert.match(fingerprint, /^([0-9A-F]{2}:){31}[0-9A-F]{2}$/);
  }
});

test('the app is built and signed on GitHub, and its key never enters the repository', () => {
  const workflow = read('.github/workflows/android.yml');
  assert.match(workflow, /secrets\.ANDROID_KEYSTORE_BASE64/);
  assert.match(workflow, /upload-artifact/);
  assert.match(read('.gitignore'), /^\*\.jks$/m);
});
