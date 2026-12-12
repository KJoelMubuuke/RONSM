// Screens: Lessons Catalogue, Subject Lessons, Topic Lessons and Lesson Details (students). Text only: nothing from
// the API is read as HTML.
import { onSubmit, fieldsOf } from '../../shared/ui/forms.js';

export const LESSON_DETAILS = '/content/pages/lesson-details/LessonDetails.html';
export const SUBJECT_LESSONS = '/content/pages/subject-lessons/SubjectLessons.html';
export const TOPIC_LESSONS = '/content/pages/topic-lessons/TopicLessons.html';
const notAvailable = what => `This ${what} is not available. It may have been removed, or the link is incomplete.`;

/** A page's address with the given query, leaving out the parts that are empty. */
function address(path, query) {
  const search = new URLSearchParams();
  for (const [name, value] of Object.entries(query)) if (value) search.append(name, value);
  const text = search.toString();
  return text ? `${path}?${text}` : path;
}

/** Finds a page's slot in the view, or above it (the breadcrumb is outside the view). */
const slots = (view, document, key) => name => view.querySelector(`[data-${key}=${name}]`) ?? document.querySelector(`[data-${key}=${name}]`);
const write = (found, value) => { if (found) found.textContent = value; };
const link = (found, href) => { if (found) found.setAttribute('href', href); };
const say = (view, document, text) => view.replaceChildren(element(document, 'p', 'font-body text-body-lg text-on-surface', text));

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

function showLessons(list, document, lessons, none) {
  if (lessons.length === 0) {
    list.replaceChildren(element(document, 'p', 'col-span-full font-body text-body-md text-text-muted', none));
    return;
  }
  list.replaceChildren(...lessons.map(lesson => lessonCard(document, lesson)));
}

/**
 * FR-010, FR-011, FR-012, FR-020, SRS 8.2: the filters (class, subject, topic, access, keyword) and one card per
 * lesson. Choosing a filter or searching lists the lessons again. Gives a promise for the first showing.
 */
export function bindLessonsCatalogue({ filters, list }, { catalogue, document }) {
  const field = name => filters.querySelector(`[name=${name}]`);

  async function show() {
    showLessons(list, document, await catalogue.lessons(fieldsOf(filters)), 'No lesson matches these filters yet.');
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

/** Something the API cannot find (404), or a malformed id in the link (400), is null: the page says it is missing. */
async function found(load) {
  try {
    return await load();
  } catch (error) {
    if (error.status === 404 || error.status === 400) return null;
    throw error;
  }
}

/** 'Physics (S4)', or 'Physics' for every class. */
const subjectIn = ({ subject, level }) => (level ? `${subject.name} (${level.code})` : subject.name);
/** 'S4 Physics', or 'Physics' for every class. */
const levelAndSubject = ({ subject, level }) => [level?.code, subject.name].filter(Boolean).join(' ');
const recorded = count => (count === 0 ? 'No recorded lessons yet' : `${count} recorded lesson${count === 1 ? '' : 's'}`);

/**
 * FR-010, FR-011: the lessons of one subject, for the class in the link or the student's own class, with a way to
 * each of the subject's topics. The link gives subjectId and, optionally, educationLevelId.
 */
export async function bindSubjectLessons(view, { catalogue, query, document }) {
  const place = query.subjectId ? await found(() => catalogue.place(query)) : null;
  if (!place?.subject) return say(view, document, notAvailable('subject'));
  const educationLevelId = place.level?.id ?? '';
  const lessons = await catalogue.lessons({ educationLevelId, subjectId: place.subject.id });

  const slot = slots(view, document, 'place');
  write(slot('crumb'), subjectIn(place));
  write(slot('title'), `${levelAndSubject(place)} Lessons`);
  write(slot('summary'), recorded(lessons.length));
  const topics = view.querySelector('[data-list=topics]');
  if (topics && place.topics.length > 0) {
    topics.replaceChildren(...place.topics.map(topic => {
      const chip = element(document, 'a', 'inline-flex items-center min-h-[44px] px-gutter-md rounded-full border border-outline-subtle bg-surface-card text-primary hover:bg-surface-blue-tint font-label text-label-md', topic.name);
      chip.setAttribute('href', address(TOPIC_LESSONS, { subjectId: place.subject.id, topicId: topic.id, educationLevelId }));
      return chip;
    }));
    view.querySelector('[data-part=topics]').hidden = false;
  }
  showLessons(view.querySelector('[data-list=lessons]'), document, lessons, 'No lesson in this subject yet.');
}

/** FR-011: the lessons on one topic. The link gives subjectId, topicId and, optionally, educationLevelId. */
export async function bindTopicLessons(view, { catalogue, query, document }) {
  const place = query.subjectId && query.topicId ? await found(() => catalogue.place(query)) : null;
  if (!place?.subject || !place.topic) return say(view, document, notAvailable('topic'));
  const educationLevelId = place.level?.id ?? '';
  const lessons = await catalogue.lessons({ educationLevelId, subjectId: place.subject.id, topicId: place.topic.id });

  const slot = slots(view, document, 'place');
  write(slot('subject'), subjectIn(place));
  link(slot('subject'), address(SUBJECT_LESSONS, { subjectId: place.subject.id, educationLevelId }));
  write(slot('crumb'), place.topic.name);
  write(slot('badge'), `Topic • ${levelAndSubject(place)}`);
  write(slot('title'), place.topic.name);
  write(slot('summary'), recorded(lessons.length));
  showLessons(view.querySelector('[data-list=lessons]'), document, lessons, 'No lesson on this topic yet.');
}

/**
 * FR-012, FR-020: one lesson's page, with links to more lessons in its subject and on its topic (FR-010, FR-011).
 * A missing or unknown lesson says so instead of showing an empty page.
 */
export async function bindLessonDetails(view, { catalogue, id, document }) {
  const lesson = id ? await found(() => catalogue.lesson(id)) : null;
  if (!lesson) return say(view, document, notAvailable('lesson'));
  const slot = slots(view, document, 'lesson');
  const text = (name, value) => write(slot(name), value);
  text('crumb', lesson.title);
  text('title', lesson.title);
  text('description', lesson.description ?? '');
  text('meta', [lesson.subject, lesson.level].filter(Boolean).join(' • '));
  link(slot('meta'), address(SUBJECT_LESSONS, { subjectId: lesson.subjectId, educationLevelId: lesson.educationLevelId }));
  text('topic', lesson.topic ? `Topic: ${lesson.topic}` : '');
  const topic = slot('topic');
  if (topic) {
    topic.hidden = !lesson.topicId;
    if (lesson.topicId) link(topic, address(TOPIC_LESSONS, { subjectId: lesson.subjectId, topicId: lesson.topicId, educationLevelId: lesson.educationLevelId }));
  }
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
