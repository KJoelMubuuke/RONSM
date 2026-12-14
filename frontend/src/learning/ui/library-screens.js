// Screens: the student's favourite lessons (FR-016) and library (FR-046, FR-047, FR-063). Tested in
// test/learning/library-screens.test.js.
import { accessBadge, element, showCards, write } from '../../shared/ui/elements.js';
import { showMessage } from '../../shared/ui/forms.js';
import { detailsOf, offlineOf, playerOf, progressBar, watchLabel } from './learning-elements.js';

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

const PRIMARY = 'flex-1 inline-flex items-center justify-center min-h-[44px] px-gutter-md rounded bg-primary text-on-primary hover:bg-secondary-blue font-label text-label-lg';
const SECONDARY = 'inline-flex items-center justify-center min-h-[44px] px-gutter-md rounded border border-secondary-blue text-secondary-blue hover:bg-surface-blue-tint font-label text-label-lg disabled:opacity-60';

function linkTo(document, href, text, className) {
  const made = element(document, 'a', className, text);
  made.setAttribute('href', href);
  return made;
}

function shelfCard(document, item, top, actions) {
  const article = element(document, 'article', 'bg-surface-card border border-outline-subtle rounded-lg p-gutter-lg flex flex-col justify-between gap-gutter-md');
  const about = element(document, 'div');
  about.append(top, element(document, 'h3', 'font-title text-title-md text-on-surface', item.title));
  if (item.paper) about.append(element(document, 'p', 'font-body text-body-sm text-text-muted mt-1', `Solves ${item.paper}`));
  const buttons = element(document, 'div', 'flex flex-wrap gap-gutter-sm');
  buttons.append(...actions);
  article.append(about, buttons);
  return article;
}

/** FR-046, FR-047: a purchase, opened on its page, and kept offline where its kind can be (SRS 13.2). */
function purchasedCard(document, item) {
  const top = element(document, 'div', 'flex items-center justify-between gap-gutter-sm mb-1');
  top.append(
    element(document, 'span', 'font-label text-label-md text-secondary-blue', item.place),
    element(document, 'span', 'px-2 py-0.5 rounded-full bg-primary-green text-on-primary-green font-label text-label-sm', 'Purchased'));
  const actions = [linkTo(document, detailsOf(item), `Open ${item.noun}`, PRIMARY)];
  if (item.downloadable) actions.push(linkTo(document, offlineOf(item), 'Offline Copy', SECONDARY));
  return shelfCard(document, item, top, actions);
}

/** FR-026, FR-063: a saved resource that is not a lesson, opened on its page, and removed from the list. */
function savedCard(document, item, remove) {
  const top = element(document, 'span', 'block font-label text-label-md text-secondary-blue mb-1', [item.noun, item.place].filter(Boolean).join(' • '));
  const forget = element(document, 'button', SECONDARY, 'Remove');
  forget.setAttribute('type', 'button');
  forget.setAttribute('aria-label', `Remove “${item.title}” from saved`);
  forget.addEventListener('click', () => remove(item, forget));
  return shelfCard(document, item, top, [linkTo(document, detailsOf(item), `Open ${item.noun}`, PRIMARY), forget]);
}

/** FR-046, FR-047, FR-063: what the student bought and the materials they saved, counted in the tabs. */
export async function bindMyLibrary(view, { library, document }) {
  const shelves = await library.shelves();
  let { saved } = shelves;
  const tab = name => view.querySelector(`[data-library=${name}]`);
  write(tab('purchased-tab'), `Purchased (${shelves.purchased.length})`);
  write(tab('lessons-tab'), `Saved Lessons (${shelves.savedLessons})`);
  showCards(view.querySelector('[data-list=purchased]'), document, shelves.purchased, purchasedCard,
    'Nothing bought yet. Premium guides you buy appear here, ready to open.');

  const list = view.querySelector('[data-list=saved]');
  const show = () => {
    write(tab('saved-tab'), `Saved Materials (${saved.length})`);
    showCards(list, document, saved, (doc, item) => savedCard(doc, item, remove),
      'No saved materials yet. Choose Save on a material, paper or guide to keep it here.');
  };
  async function remove(item, button) {
    button.disabled = true;
    try {
      await library.forget(item);
      saved = saved.filter(other => other !== item);
      show();
    } catch (error) {
      button.disabled = false;
      showMessage(view, error.message, document);
    }
  }
  show();
}
