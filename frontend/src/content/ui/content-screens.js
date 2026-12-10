// Screens: Lessons Catalogue and Lesson Details (students). Text only: nothing from the API is read as HTML.
import { onSubmit, fieldsOf } from '../../shared/ui/forms.js';

export const LESSON_DETAILS = '/content/pages/lesson-details/LessonDetails.html';
const NOT_AVAILABLE = 'This lesson is not available. It may have been removed, or the link is incomplete.';

function element(document, tag, className, text) {
  const made = document.createElement(tag);
  if (className) made.className = className;
  if (text !== undefined) made.textContent = text;
  return made;
}

function option(document, value, text) {
  const made = element(document, 'option', '', text);
  made.value = value;
  return made;
}

function fill(select, document, first, items, label = item => item.name) {
  select.replaceChildren(option(document, '', first), ...items.map(item => option(document, item.id, label(item))));
}

/** FR-020: FREE in green, PREMIUM in blue with a lock, as in the design. */
function accessBadge(document, access) {
  if (access !== 'PREMIUM') return element(document, 'span', 'px-2 py-0.5 rounded-full bg-primary-green text-on-primary-green font-label text-label-sm', 'FREE');
  const badge = element(document, 'span', 'inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-primary text-on-primary font-label text-label-sm');
  const lock = element(document, 'span', 'material-symbols-outlined text-[13px]', 'lock');
  lock.setAttribute('aria-hidden', 'true');
  badge.append(lock, 'PREMIUM');
  return badge;
}

/** FR-012: one lesson card: access, subject, class, duration, title, topic, and the way to its page. */
function lessonCard(document, lesson) {
  const article = element(document, 'article', 'h-full bg-surface-card border border-outline-subtle rounded-lg overflow-hidden shadow-sm flex flex-col justify-between');
  const picture = element(document, 'div', 'relative aspect-video bg-surface-blue-tint flex items-center justify-center');
  const play = element(document, 'span', 'material-symbols-outlined text-[48px] text-secondary-blue', 'play_circle');
  play.setAttribute('aria-hidden', 'true');
  const corner = element(document, 'div', 'absolute top-2 right-2');
  corner.append(accessBadge(document, lesson.access));
  picture.append(play, corner);

  const body = element(document, 'div', 'p-gutter-md flex flex-col gap-gutter-xs');
  body.append(
    element(document, 'span', 'font-label text-label-md text-secondary-blue', [lesson.subject, lesson.level, lesson.duration].filter(Boolean).join(' • ')),
    element(document, 'h3', 'font-title text-title-md text-on-surface', lesson.title));
  if (lesson.topic) body.append(element(document, 'p', 'font-body text-body-sm text-text-muted', `Topic: ${lesson.topic}`));
  if (lesson.price) body.append(element(document, 'p', 'font-label text-label-md text-primary', lesson.price));
  const top = element(document, 'div');
  top.append(picture, body);

  const actions = element(document, 'div', 'px-gutter-md pb-gutter-md flex items-center gap-gutter-sm');
  const open = element(document, 'a', 'flex-1 inline-flex items-center justify-center min-h-[44px] px-gutter-md rounded bg-primary text-on-primary hover:bg-secondary-blue font-label text-label-lg transition-colors duration-state-change', 'View Lesson');
  open.setAttribute('href', `${LESSON_DETAILS}?id=${encodeURIComponent(lesson.id)}`);
  actions.append(open);

  article.append(top, actions);
  return article;
}

/**
 * FR-010, FR-011, FR-012, FR-020, SRS 8.2: the filters (class, subject, topic, access, keyword) and one card per
 * lesson. Choosing a filter or searching lists the lessons again. Gives a promise for the first showing.
 */
export function bindLessonsCatalogue({ filters, list }, { catalogue, document }) {
  const field = name => filters.querySelector(`[name=${name}]`);

  async function show() {
    const lessons = await catalogue.lessons(fieldsOf(filters));
    if (lessons.length === 0) {
      list.replaceChildren(element(document, 'p', 'md:col-span-3 font-body text-body-md text-text-muted', 'No lesson matches these filters yet.'));
      return;
    }
    list.replaceChildren(...lessons.map(lesson => lessonCard(document, lesson)));
  }
  const showing = action => async () => {
    try {
      await action();
    } catch (error) {
      list.replaceChildren(element(document, 'p', 'md:col-span-3 font-body text-body-md text-error', error.message));
    }
  };

  async function fillTopics() {
    fill(field('topicId'), document, 'All topics', await catalogue.topicsOf(field('subjectId').value));
    field('topicId').value = '';
  }

  field('subjectId').addEventListener('change', showing(async () => { await fillTopics(); await show(); }));
  for (const name of ['educationLevelId', 'topicId', 'access']) field(name).addEventListener('change', showing(show));
  onSubmit(filters, show, document);

  return (async () => {
    const { levels, subjects, levelId } = await catalogue.choices();
    fill(field('educationLevelId'), document, 'All classes', levels, level => `${level.name} (${level.code})`);
    field('educationLevelId').value = levelId;
    fill(field('subjectId'), document, 'All subjects', subjects);
    await fillTopics();
    await show();
  })();
}

/** FR-012, FR-020: one lesson's page. A missing or unknown lesson says so instead of showing an empty page. */
export async function bindLessonDetails(view, { catalogue, id, document }) {
  const notAvailable = () => view.replaceChildren(element(document, 'p', 'font-body text-body-lg text-on-surface', NOT_AVAILABLE));
  if (!id) return notAvailable();
  let lesson;
  try {
    lesson = await catalogue.lesson(id);
  } catch (error) {
    if (error.status === 404 || error.status === 400) return notAvailable();
    throw error;
  }
  const slot = name => view.querySelector(`[data-lesson=${name}]`) ?? document.querySelector(`[data-lesson=${name}]`); // the breadcrumb is above the panel
  const text = (name, value) => { const found = slot(name); if (found) found.textContent = value; };
  text('crumb', lesson.title);
  text('title', lesson.title);
  text('description', lesson.description ?? '');
  text('meta', [lesson.subject, lesson.level].filter(Boolean).join(' • '));
  text('topic', lesson.topic ? `Topic: ${lesson.topic}` : '');
  text('duration', lesson.duration);
  const access = slot('access');
  if (access) {
    access.textContent = lesson.access === 'PREMIUM' ? 'PREMIUM' : 'FREE';
    access.className = `px-2 py-0.5 rounded-full font-label text-label-sm ${lesson.access === 'PREMIUM' ? 'bg-primary text-on-primary' : 'bg-primary-green text-on-primary-green'}`;
  }
  const price = slot('price');
  if (price) {
    price.textContent = lesson.price ? `Price: ${lesson.price}` : '';
    price.hidden = !lesson.price;
  }
}
