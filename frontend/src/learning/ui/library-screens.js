// Screens: the student's favourite lessons (FR-016) and library (FR-046, FR-063). Tested in
// test/learning/library-screens.test.js.
import { accessBadge, element, showCards } from '../../shared/ui/elements.js';
import { showMessage } from '../../shared/ui/forms.js';
import { playerOf, progressBar, watchLabel } from './learning-elements.js';

function favouriteCard(document, lesson, remove) {
  const article = element(document, 'article', 'h-full bg-surface-card border border-outline-subtle rounded-lg overflow-hidden shadow-sm flex flex-col justify-between');
  const picture = element(document, 'div', 'relative aspect-video bg-surface-blue-tint flex items-center justify-center');
  const play = element(document, 'span', 'material-symbols-outlined text-[48px] text-secondary-blue', 'play_circle');
  play.setAttribute('aria-hidden', 'true');
  const corner = element(document, 'div', 'absolute top-2 right-2');
  corner.append(accessBadge(document, lesson.access));
  picture.append(play, corner);

  const body = element(document, 'div', 'p-gutter-md flex flex-col gap-gutter-xs');
  body.append(
    element(document, 'span', 'font-label text-label-md text-secondary-blue', [lesson.place, lesson.duration].filter(Boolean).join(' • ')),
    element(document, 'h3', 'font-title text-title-md text-on-surface', lesson.title));
  if (lesson.topic) body.append(element(document, 'p', 'font-body text-body-sm text-text-muted', `Topic: ${lesson.topic}`));
  body.append(progressBar(document, lesson.progress));
  const top = element(document, 'div');
  top.append(picture, body);

  const actions = element(document, 'div', 'px-gutter-md pb-gutter-md flex items-center gap-gutter-sm');
  const watch = element(document, 'a', 'flex-1 inline-flex items-center justify-center min-h-[44px] px-gutter-md rounded bg-primary text-on-primary hover:bg-secondary-blue font-label text-label-lg transition-colors duration-state-change', watchLabel(lesson.progress));
  watch.setAttribute('href', playerOf(lesson));
  const unfavourite = element(document, 'button', 'inline-flex items-center justify-center w-[44px] h-[44px] rounded border border-outline-subtle text-error hover:bg-surface-blue-tint disabled:opacity-60');
  unfavourite.setAttribute('type', 'button');
  unfavourite.setAttribute('aria-label', `Remove “${lesson.title}” from favourites`);
  const heart = element(document, 'span', 'material-symbols-outlined', 'heart_minus');
  heart.setAttribute('aria-hidden', 'true');
  unfavourite.append(heart);
  unfavourite.addEventListener('click', () => remove(lesson, unfavourite));
  actions.append(watch, unfavourite);

  article.append(top, actions);
  return article;
}

/** FR-016: the saved lessons, each with how far it got and a way to remove it (FR-063). */
export async function bindFavouriteLessons(view, { library, document }) {
  const list = view.querySelector('[data-list=favourites]');
  let lessons = await library.favouriteLessons();
  const show = () => showCards(list, document, lessons, (doc, lesson) => favouriteCard(doc, lesson, remove),
    'No favourite lessons yet. Open a lesson and choose Save to favourites to keep it here.');
  async function remove(lesson, button) {
    button.disabled = true;
    try {
      await library.forget(lesson);
      lessons = lessons.filter(item => item !== lesson);
      show();
    } catch (error) {
      button.disabled = false;
      showMessage(view, error.message, document);
    }
  }
  show();
}
