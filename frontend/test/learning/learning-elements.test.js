import { test } from 'node:test';
import assert from 'node:assert/strict';
import { clock, detailsOf, offlineOf, playerOf, watchLabel } from '../../src/learning/ui/learning-elements.js';

test('a place in a lesson is written as minutes and seconds, with hours past the first hour (FR-014)', () => {
  assert.equal(clock(860), '14:20');
  assert.equal(clock(59.9), '0:59');
  assert.equal(clock(3723), '1:02:03');
  assert.equal(clock(-5), '0:00');
});

test('each kind leads to its own details page; a lesson also to the player; a copy to its download page', () => {
  assert.equal(detailsOf({ kind: 'question-papers', id: 'p/1' }), '/content/pages/question-paper-details/QuestionPaperDetails.html?id=p%2F1');
  assert.equal(detailsOf({ kind: 'videos', id: 'x' }), null);
  assert.equal(playerOf({ id: 'les-1' }), '/learning/pages/video-lesson-player/VideoLessonPlayer.html?id=les-1');
  assert.equal(offlineOf({ kind: 'materials', id: 'm-1' }), '/learning/pages/download-details/DownloadDetails.html?kind=materials&id=m-1');
});

test('the player button says whether a lesson starts, carries on or plays again (FR-014, FR-061)', () => {
  assert.equal(watchLabel({ completed: false, resumeAt: 0 }), 'Watch Lesson');
  assert.equal(watchLabel({ completed: false, resumeAt: 12 }), 'Continue Watching');
  assert.equal(watchLabel({ completed: true, resumeAt: 12 }), 'Watch Again');
});
