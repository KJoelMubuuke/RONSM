// Screen: the Student Dashboard (SRS 8.1). Tested in test/learning/home-screens.test.js.
import { accessBadge, address, element, link, showCards, write } from '../../shared/ui/elements.js';
import { detailsOf, playerOf, progressBar } from './learning-elements.js';

const LESSONS = '/content/pages/lessons-catalogue/LessonsCatalogue.html';
const SUBJECT_LESSONS = '/content/pages/subject-lessons/SubjectLessons.html';
/** FR-005: where a student chooses their class and subjects. */
const SETUP = '/accounts/pages/student-profile-setup/StudentProfileSetup.html';

const CARD = 'h-full bg-surface-card text-on-surface-card border border-outline-subtle rounded-lg p-gutter-lg shadow-sm flex flex-col justify-between gap-gutter-md';
const PRIMARY = 'inline-flex items-center justify-center gap-gutter-xs min-h-[44px] px-gutter-md py-gutter-sm rounded bg-primary text-on-primary hover:bg-secondary-blue font-label text-label-lg transition-colors duration-state-change';
const PLACE = 'font-label text-label-md text-secondary-blue';
const MUTED = 'font-body text-body-sm text-text-muted';

function linkTo(document, className, text, href) {
  const made = element(document, 'a', className, text);
  made.setAttribute('href', href);
  return made;
}

/** FR-010, FR-011: a subject leads to its lessons at the student's class, or at every class. */
function subjectCard(level) {
  return (document, subject) => {
    const card = linkTo(document, `${CARD} hover:border-secondary-blue transition-colors duration-state-change`, undefined,
      address(SUBJECT_LESSONS, { subjectId: subject.id, educationLevelId: level?.id }));
    const top = element(document, 'div', 'flex flex-col gap-gutter-sm');
    const icon = element(document, 'span', 'material-symbols-outlined text-[24px]', 'menu_book');
    icon.setAttribute('aria-hidden', 'true');
    const tile = element(document, 'div', 'w-11 h-11 rounded bg-surface-blue-tint text-on-surface-blue-tint flex items-center justify-center shrink-0');
    tile.append(icon);
    top.append(tile, element(document, 'h3', 'font-title text-title-md text-primary', subject.name));
    const go = element(document, 'div', 'flex items-center justify-between text-secondary-blue pt-gutter-sm border-t border-outline-subtle');
    go.append(element(document, 'span', 'font-label text-label-lg', 'Explore Subject'));
    card.append(top, go);
    return card;
  };
}

/** FR-060, FR-014: a lesson being watched, how far it got, and the way back to it. */
function watchingCard(document, lesson) {
  const card = element(document, 'article', 'h-full bg-surface-card border border-outline-subtle rounded-lg overflow-hidden shadow-sm flex flex-col justify-between');
  const picture = element(document, 'div', 'relative aspect-video bg-surface-blue-tint flex items-center justify-center');
  const play = element(document, 'span', 'material-symbols-outlined text-[48px] text-secondary-blue', 'play_circle');
  play.setAttribute('aria-hidden', 'true');
  const corner = element(document, 'div', 'absolute top-2 right-2');
  corner.append(accessBadge(document, lesson.access));
  picture.append(play, corner);
  const body = element(document, 'div', 'p-gutter-md flex flex-col gap-gutter-xs');
  body.append(element(document, 'span', PLACE, lesson.place), element(document, 'h3', 'font-title text-title-md text-on-surface', lesson.title),
    progressBar(document, lesson.progress));
  const top = element(document, 'div');
  top.append(picture, body);
  const actions = element(document, 'div', 'px-gutter-md pb-gutter-md');
  actions.append(linkTo(document, `w-full ${PRIMARY}`, 'Resume Lesson', playerOf(lesson)));
  card.append(top, actions);
  return card;
}

/** A paper or guide card: where it sits, its badge, title, the lines under it, and the way to its page. */
function documentCard(action, lines) {
  return (document, item) => {
    const card = element(document, 'article', CARD);
    const top = element(document, 'div', 'flex flex-col gap-gutter-sm');
    const header = element(document, 'header', 'flex items-center justify-between gap-gutter-sm');
    header.append(element(document, 'span', PLACE, item.place), accessBadge(document, item.access));
    top.append(header, element(document, 'h3', 'font-title text-title-sm text-on-surface', item.title),
      ...lines(item).filter(Boolean).map(line => element(document, 'p', MUTED, line)));
    const footer = element(document, 'footer', 'flex items-center justify-between gap-gutter-sm pt-gutter-sm border-t border-outline-subtle');
    if (item.price) footer.append(element(document, 'span', 'font-title text-title-md text-primary tabular-nums', item.price));
    footer.append(linkTo(document, PRIMARY, action, detailsOf(item)));
    card.append(top, footer);
    return card;
  };
}

/** FR-057, FR-058: one line per lesson or material: title, where it sits and its detail, and its badge. */
function line(document, item) {
  const row = element(document, 'li', 'p-gutter-sm rounded border border-outline-subtle hover:border-secondary-blue transition-colors duration-state-change');
  const go = linkTo(document, 'flex items-start justify-between gap-gutter-sm', undefined, detailsOf(item));
  const words = element(document, 'div', 'min-w-0');
  words.append(element(document, 'p', 'font-title text-title-sm text-on-surface', item.title),
    element(document, 'p', MUTED, [item.place, item.detail].filter(Boolean).join(' • ')));
  const badge = element(document, 'div', 'shrink-0');
  badge.append(accessBadge(document, item.access));
  go.append(words, badge);
  row.append(go);
  return row;
}

/** SRS 8.1: the dashboard, filled from the home use case. */
export async function bindStudentDashboard(view, { home, document }) {
  const overview = await home.overview();
  const { level } = overview;
  const slot = name => view.querySelector(`[data-home=${name}]`);
  const list = name => view.querySelector(`[data-list=${name}]`);

  // FR-005: the class, in the top bar and the welcome; without one, the way to choose it.
  for (const badge of document.querySelectorAll('[data-home=level]')) badge.textContent = level ? `${level.code} • ${level.name}` : 'No class chosen';
  const choose = view.querySelector('[data-part=choose]');
  if (choose) choose.hidden = Boolean(level);
  link(slot('choose'), SETUP);

  // FR-060, FR-014: the words go in the button's label, when it has one, so its icon stays.
  const next = overview.continueWith;
  const button = slot('continue');
  write(button?.querySelector('[data-part=label]') ?? button, next ? 'Continue Learning' : 'Browse Lessons');
  link(button, next ? playerOf(next) : LESSONS);

  write(slot('opened'), String(overview.counts.opened));
  write(slot('completed'), `${overview.counts.completed} / ${overview.counts.opened}`);

  showCards(list('subjects'), document, overview.subjects, subjectCard(level), 'No subjects yet.');
  showCards(list('watching'), document, overview.watching, watchingCard, 'No lessons in progress yet. Start one from the lessons catalogue.');
  showCards(list('papers'), document, overview.papers, documentCard('View Paper', paper => [paper.detail]), 'No free question papers for your class yet.');
  showCards(list('guides'), document, overview.guides,
    documentCard('View Guide', guide => [guide.paper && `Linked paper: ${guide.paper}`]), 'No premium guides for your class yet.');
  showCards(list('lessons'), document, overview.lessons, line, 'No lessons added for your class yet.');
  showCards(list('materials'), document, overview.materials, line, 'No materials recommended yet.');
}
