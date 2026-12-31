// A-51: the Android app is the web app, opened full screen from the live site (a Trusted Web Activity). Android
// shows it without a browser bar only when the app and the site name each other, so these must stay in step.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '..', '..');
const read = path => readFileSync(join(ROOT, path), 'utf8');

const manifest = read('android/app/src/main/AndroidManifest.xml');
const gradle = read('android/app/build.gradle');
const strings = read('android/app/src/main/res/values/strings.xml');
const links = JSON.parse(read('frontend/src/.well-known/assetlinks.json'));
const readme = read('README.md');
const render = read('render.yaml');

const site = new URL(manifest.match(/trusted\.DEFAULT_URL"\s+android:value="([^"]+)"/)[1]);
const applicationId = gradle.match(/applicationId\s+'([^']+)'/)[1];

test("the app opens RONSM's own domain, the address the README gives for the live web app", () => {
  const live = new URL(readme.match(/\[\*\*Live web app\*\*\]\((https:[^)]+)\)/)[1]);
  assert.equal(site.protocol, 'https:');
  assert.equal(site.host, live.host);
  assert.doesNotMatch(site.host, /onrender\.com$/, "the platform's own domain, not the hosting company's");
  assert.match(manifest, new RegExp(`android:host="${site.host}"`), 'links to the site open in the app');
});

test('payment returns and password-reset links use the same address, so they open in the app', () => {
  const webUrl = render.match(/key: PLATFORM_WEB_URL\s+value: (\S+)/)[1];
  assert.equal(new URL(webUrl).origin, site.origin);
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

test('the app shows the RONSM logo while the site loads, instead of a blank screen', () => {
  assert.match(manifest, /trusted\.SPLASH_IMAGE_DRAWABLE"\s+android:resource="@drawable\/splash"/);
  assert.ok(existsSync(join(ROOT, 'android/app/src/main/res/drawable-xxhdpi/splash.png')), 'the full logo, words and all');
  assert.match(manifest, /trusted\.SPLASH_SCREEN_BACKGROUND_COLOR"\s+android:resource="@color\/splash_background"/);
  assert.match(read('android/app/src/main/res/values/colors.xml'), /name="splash_background">#FFFFFF</, 'the logo sits on white');
  // The browser draws the logo from a file the app shares with it.
  const authority = manifest.match(/trusted\.FILE_PROVIDER_AUTHORITY"\s+android:value="([^"]+)"/)[1];
  assert.equal(authority, `${applicationId}.fileprovider`);
  assert.match(manifest, new RegExp(`android:authorities="${authority}"`));
  assert.match(read('android/app/src/main/res/xml/filepaths.xml'), /<files-path[^>]+path="twa_splash\/"/);
});

test('on a phone without a browser that can open it full screen, the app still opens full screen in its own view', () => {
  assert.match(manifest, /trusted\.FALLBACK_STRATEGY"\s+android:value="webview"/);
  assert.match(manifest, /android:name="com\.google\.androidbrowserhelper\.trusted\.WebViewFallbackActivity"/);
});

test("the app's home-screen icon is the site's icon, shaped by the phone, on the brand navy", () => {
  const RES = 'android/app/src/main/res';
  assert.match(manifest, /android:icon="@mipmap\/ic_launcher"/);
  const adaptive = read(`${RES}/mipmap-anydpi-v26/ic_launcher.xml`);
  assert.match(adaptive, /<background android:drawable="@color\/primary"\s*\/>/);
  assert.match(adaptive, /<foreground android:drawable="@drawable\/ic_launcher_foreground"\s*\/>/);
  // The same drawing as the browser tab's icon: every colour of favicon.svg but its navy tile.
  const drawing = read('frontend/src/shared/ui/favicon.svg');
  const foreground = read(`${RES}/drawable/ic_launcher_foreground.xml`);
  assert.match(foreground, /android:viewportWidth="108"/);
  const colours = new Set(drawing.match(/#[0-9A-F]{6}/g).filter(colour => colour !== '#173B70'));
  assert.ok(colours.size >= 6);
  for (const colour of colours) assert.match(foreground, new RegExp(colour), colour);
  // Phones older than Android 8 use a picture of it.
  const legacy = readFileSync(join(ROOT, `${RES}/mipmap-xxxhdpi/ic_launcher.png`));
  assert.deepEqual([legacy.readUInt32BE(16), legacy.readUInt32BE(20)], [192, 192]);
});
