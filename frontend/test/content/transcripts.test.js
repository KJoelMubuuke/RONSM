import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createTranscripts, cuesOf } from '../../src/content/application/transcripts.js';
import { apiError, fakeApi } from '../fakes.js';

const VTT = `WEBVTT

NOTE written by the teacher

1
00:00:15.000 --> 00:00:20.500
<v Teacher>Welcome to Senior Four Mathematics.</v>
Today we solve quadratic equations.

00:14:20.000 --> 00:14:25.000 align:start
When the discriminant is positive

01:02:03.000 --> 01:02:05.000
the parabola crosses the x-axis twice.
`;

test('FR-017: a WebVTT transcript is read as lines, each with the time it is said, without notes or voice tags', () => {
  assert.deepEqual(cuesOf(VTT), [
    { at: '00:15', seconds: 15, text: 'Welcome to Senior Four Mathematics. Today we solve quadratic equations.' },
    { at: '14:20', seconds: 860, text: 'When the discriminant is positive' },
    { at: '1:02:03', seconds: 3723, text: 'the parabola crosses the x-axis twice.' },
  ]);
  assert.deepEqual(cuesOf('WEBVTT\n'), []);
});

const catalogue = { lesson: async id => ({ id, title: 'Solving quadratic equations', subject: 'Mathematics', level: 'S4' }) };

test('FR-017: a lesson\'s transcript comes with its title and place, read through the signed link', async () => {
  const { api } = fakeApi({ transcript: { storageKey: 'transcripts/x.vtt', url: 'https://files.example/x.vtt?sig' } });
  const links = [];

  const found = await createTranscripts({ api, catalogue, fetchText: async url => { links.push(url); return VTT; } }).load('les-1');

  assert.deepEqual([found.title, found.place, found.cues.length, found.url], ['Solving quadratic equations', 'Mathematics • S4', 3, 'https://files.example/x.vtt?sig']);
  assert.deepEqual(links, ['https://files.example/x.vtt?sig']);
});

test('FR-017: a lesson without a transcript has no lines; a refusal (premium not bought) reaches the screen', async () => {
  const none = createTranscripts({ api: fakeApi({ transcript: apiError(404) }).api, catalogue, fetchText: async () => VTT });
  const refused = createTranscripts({ api: fakeApi({ transcript: apiError(403) }).api, catalogue, fetchText: async () => VTT });

  assert.equal((await none.load('les-1')).cues, null);
  await assert.rejects(refused.load('les-1'), { status: 403 });
});
