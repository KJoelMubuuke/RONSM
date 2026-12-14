// The parts the learning screens are built from: the pages they lead to, and the bar of how far a lesson got.
import { address, element } from '../../shared/ui/elements.js';

export const PLAYER = '/learning/pages/video-lesson-player/VideoLessonPlayer.html';

/** Each kind's details page, where it is opened, saved, downloaded or bought (content's pages). */
const DETAILS = {
  lessons: '/content/pages/lesson-details/LessonDetails.html',
  materials: '/content/pages/material-details/MaterialDetails.html',
  'question-papers': '/content/pages/question-paper-details/QuestionPaperDetails.html',
  'premium-guides': '/content/pages/premium-guide-details/PremiumGuideDetails.html',
};

export const detailsOf = ({ kind, id }) => (DETAILS[kind] ? address(DETAILS[kind], { id }) : null);

/** SRS 7.6, 13: a copy kept on this device, or the offer to keep one. */
export const DOWNLOAD_DETAILS = '/learning/pages/download-details/DownloadDetails.html';
export const offlineOf = ({ kind, id }) => address(DOWNLOAD_DETAILS, { kind, id });

/** A lesson is watched in the player, at the position the player finds (FR-014). */
export const playerOf = ({ id }) => address(PLAYER, { id });

/** FR-014, FR-061: a green bar as long as the share watched, with its label. */
export function progressBar(document, progress) {
  const row = element(document, 'div', 'mt-2 flex items-center gap-2');
  const track = element(document, 'div', 'flex-1 h-2 rounded-full bg-surface overflow-hidden');
  const bar = element(document, 'div', 'h-full bg-secondary-green rounded-full');
  bar.setAttribute('data-part', 'bar');
  bar.setAttribute('style', `width:${progress.percent}%`);
  track.setAttribute('role', 'presentation');
  track.append(bar);
  const label = element(document, 'span', 'font-label text-label-sm text-primary-green tabular-nums whitespace-nowrap', progress.label);
  label.setAttribute('data-part', 'progress');
  row.append(track, label);
  return row;
}

/** What the player's button says: start, carry on, or again (FR-014, FR-061). */
export const watchLabel = progress => {
  if (progress.completed) return 'Watch Again';
  return progress.resumeAt > 0 ? 'Continue Watching' : 'Watch Lesson';
};

/** FR-014: a place in a lesson as the player shows it, 14:20 or 1:02:03. */
export function clock(seconds) {
  const whole = Math.max(0, Math.floor(seconds));
  const [hours, minutes, rest] = [Math.floor(whole / 3600), Math.floor((whole % 3600) / 60), whole % 60];
  const two = number => String(number).padStart(2, '0');
  return hours ? `${hours}:${two(minutes)}:${two(rest)}` : `${minutes}:${two(rest)}`;
}
