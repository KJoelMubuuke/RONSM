// The adapter that reads a video's length in the browser before it is uploaded (FR-012: a lesson shows its
// duration), so the person adding a lesson does not have to type it.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createVideoDuration } from '../../src/content/infrastructure/video-duration.js';

function fakeBrowser(duration) {
  const events = [];
  const document = {
    createElement: tag => ({
      tag,
      set src(link) {
        events.push(['src', link]);
        queueMicrotask(() => {
          if (duration === null) return this.onerror();
          this.duration = duration;
          this.onloadedmetadata();
        });
      },
    }),
  };
  const URL = { createObjectURL: () => { events.push(['link']); return 'blob:video-1'; }, revokeObjectURL: link => events.push(['revoke', link]) };
  return { document, URL, events };
}

test('FR-012: the length of the chosen video, in seconds', async () => {
  const browser = fakeBrowser(1499.6);

  assert.equal(await createVideoDuration(browser)({ name: 'v.mp4' }), 1499.6);
  assert.deepEqual(browser.events, [['link'], ['src', 'blob:video-1'], ['revoke', 'blob:video-1']]);
});

test('a file the browser cannot play, or one without a length, is refused with a reason', async () => {
  for (const duration of [null, Infinity, 0]) {
    const browser = fakeBrowser(duration);

    await assert.rejects(createVideoDuration(browser)({ name: 'v.mov' }), { message: 'This video cannot be read. Choose an MP4 file.' });
    assert.deepEqual(browser.events.at(-1), ['revoke', 'blob:video-1']);
  }
});
