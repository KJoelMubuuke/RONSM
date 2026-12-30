// Screen: the Video Lesson Player (FR-013 to FR-016, FR-061, SRS 8.2). Tested in test/learning/player-screens.test.js.
import { accessBadge, address, element, found, link, notAvailable, say, slots, write } from '../../shared/ui/elements.js';
import { showMessage } from '../../shared/ui/forms.js';
import { clock, detailsOf } from './learning-elements.js';

const CONFIRMATION = '/commerce/pages/purchase-confirmation/PurchaseConfirmation.html';
/** FR-017: content's page with a lesson's transcript. */
const TRANSCRIPT = '/content/pages/lesson-transcript/LessonTranscript.html';
/** FR-014: while the lesson plays, its place is kept again after this many seconds of it. */
const KEEP_EVERY = 30;

function relatedItem(document, item) {
  const row = element(document, 'a', 'p-gutter-sm rounded border border-outline-subtle hover:border-secondary-blue flex items-center justify-between gap-gutter-sm');
  row.setAttribute('href', detailsOf(item));
  const words = element(document, 'div', 'min-w-0');
  words.append(
    element(document, 'p', 'font-title text-title-sm text-on-surface', item.title),
    element(document, 'p', 'font-body text-body-sm text-text-muted', [item.noun, item.place].filter(Boolean).join(' • ')));
  row.append(words, accessBadge(document, item.access));
  return row;
}

/** FR-016: the button says whether the lesson is a favourite, and changes it. */
function bindFavourite(button, { player, lesson, saved, view, document }) {
  let favourite = saved;
  const show = () => {
    button.textContent = favourite ? 'Saved to favourites' : 'Save to favourites';
    button.setAttribute('aria-pressed', String(favourite));
  };
  show();
  button.addEventListener('click', async () => {
    button.disabled = true;
    try {
      await (favourite ? player.unfavourite(lesson) : player.favourite(lesson));
      favourite = !favourite;
      show();
    } catch (error) {
      showMessage(view, error.message, document);
    } finally {
      button.disabled = false;
    }
  });
}

/** FR-013 to FR-015, FR-061: plays from the saved place, keeps the place, changes speed and completes at the end. */
function bindVideo(view, { player, playing, slot, document, leaving }) {
  const { lesson } = playing;
  const video = slot('video');
  video.setAttribute('src', playing.url);

  video.addEventListener('loadedmetadata', () => {
    if (playing.resumeAt <= 0) return;
    video.currentTime = playing.resumeAt;
    write(slot('resumed'), `Resumed from ${clock(playing.resumeAt)}`);
    slot('resumed').hidden = false;
  });

  let kept = playing.resumeAt;
  async function keep() {
    const at = video.currentTime ?? 0;
    if (Math.abs(at - kept) < 1) return;
    kept = at;
    try {
      await player.savePosition(lesson, at);
    } catch (error) {
      showMessage(view, `Your place in this lesson was not saved: ${error.message}`, document);
    }
  }
  video.addEventListener('timeupdate', () => (Math.abs((video.currentTime ?? 0) - kept) >= KEEP_EVERY ? keep() : undefined));
  video.addEventListener('pause', keep);
  leaving?.(keep);

  video.addEventListener('ended', async () => {
    try {
      await player.complete(lesson);
      write(slot('status'), 'Lesson completed. Your progress shows it as done.');
      slot('status').hidden = false;
    } catch (error) {
      showMessage(view, error.message, document);
    }
  });

  const speed = slot('speed');
  speed?.addEventListener('change', () => { video.playbackRate = Number(speed.value); });
}

/** The Video Lesson Player: the lesson, its video or the offer to buy it, the favourite button and related materials. */
export async function bindVideoLessonPlayer(view, { player, id, document, leaving }) {
  const playing = id ? await found(() => player.load(id)) : null;
  if (!playing) return say(view, document, notAvailable('lesson'));
  const { lesson } = playing;
  const slot = slots(view, document, 'player');
  const part = name => view.querySelector(`[data-part=${name}]`);

  write(slot('crumb'), lesson.title);
  write(slot('title'), lesson.title);
  slot('access')?.replaceChildren(accessBadge(document, lesson.access));
  write(slot('about'), [lesson.place, lesson.duration, lesson.description].filter(Boolean).join(' • '));
  // FR-017: the transcript, when the lesson has one.
  const transcript = slot('transcript');
  if (transcript) {
    transcript.hidden = !lesson.transcript;
    transcript.setAttribute('href', address(TRANSCRIPT, { id: lesson.id }));
  }

  const related = view.querySelector('[data-list=related]');
  related.replaceChildren(...(playing.related.length ? playing.related.map(item => relatedItem(document, item))
    : [element(document, 'p', 'font-body text-body-md text-text-muted', 'No materials on this topic yet.')]));

  const favourite = view.querySelector('[data-action=favourite]');
  if (playing.locked) {
    part('video').hidden = true;
    part('locked').hidden = false;
    favourite.hidden = true;
    // A-52: premium lessons are not sold one by one
    write(slot('locked'), `“${lesson.title}” is a premium lesson. A lesson pass opens it and every other premium lesson, in every class, for a day, a week or a month.`);
    link(slot('buy'), address(CONFIRMATION, { kind: 'lesson-passes', id: 'DAILY' }));
    return undefined;
  }
  bindFavourite(favourite, { player, lesson, saved: playing.saved, view, document });
  bindVideo(view, { player, playing, slot, document, leaving });
  return undefined;
}
