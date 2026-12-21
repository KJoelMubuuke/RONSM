// Screens: Lessons Catalogue, Subject Lessons, Topic Lessons and Lesson Details (SRS 6.2, 8.2).
import {
  element, address, subjectAddress, slots, write, link, say, counted, subjectIn, levelAndSubject, found, notAvailable,
  accessBadge, writeAccess, writePrice, offerPurchase, showPages, bindFilters,
} from './content-elements.js';

export const LESSON_DETAILS = '/content/pages/lesson-details/LessonDetails.html';
export const SUBJECT_LESSONS = '/content/pages/subject-lessons/SubjectLessons.html';
export const TOPIC_LESSONS = '/content/pages/topic-lessons/TopicLessons.html';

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
  open.setAttribute('href', address(LESSON_DETAILS, { id: lesson.id }));
  actions.append(open);

  article.append(top, actions);
  return article;
}

const recorded = count => counted(count, 'recorded lesson', 'No recorded lessons yet');

/**
 * FR-010, FR-011, FR-012, FR-020, SRS 8.2: the filters (class, subject, topic, access, keyword) and one card per
 * lesson. Choosing a filter or searching lists the lessons again. Gives a promise for the first showing.
 */
export function bindLessonsCatalogue(elements, { catalogue, document }) {
  return bindFilters(elements, { catalogue, document, listing: catalogue.lessons, card: lessonCard, none: 'No lesson matches these filters yet.' });
}

/**
 * FR-010, FR-011: the lessons of one subject, for the class in the link or the student's own class, with a way to
 * each of the subject's topics. The link gives subjectId and, optionally, educationLevelId.
 */
export async function bindSubjectLessons(view, { catalogue, query, document }) {
  const place = query.subjectId ? await found(() => catalogue.place(query)) : null;
  if (!place?.subject) return say(view, document, notAvailable('subject'));
  const educationLevelId = place.level?.id ?? '';
  const { total } = await showPages(view.querySelector('[data-list=lessons]'), document,
    page => catalogue.lessons({ educationLevelId, subjectId: place.subject.id }, page), { card: lessonCard, none: 'No lesson in this subject yet.' });

  const slot = slots(view, document, 'place');
  write(slot('crumb'), subjectIn(place));
  write(slot('title'), `${levelAndSubject(place)} Lessons`);
  write(slot('summary'), recorded(total));
  const topics = view.querySelector('[data-list=topics]');
  if (topics && place.topics.length > 0) {
    topics.replaceChildren(...place.topics.map(topic => {
      const chip = element(document, 'a', 'inline-flex items-center min-h-[44px] px-gutter-md rounded-full border border-outline-subtle bg-surface-card text-primary hover:bg-surface-blue-tint font-label text-label-md', topic.name);
      chip.setAttribute('href', address(TOPIC_LESSONS, { subjectId: place.subject.id, topicId: topic.id, educationLevelId }));
      return chip;
    }));
    view.querySelector('[data-part=topics]').hidden = false;
  }
}

/** FR-011: the lessons on one topic. The link gives subjectId, topicId and, optionally, educationLevelId. */
export async function bindTopicLessons(view, { catalogue, query, document }) {
  const place = query.subjectId && query.topicId ? await found(() => catalogue.place(query)) : null;
  if (!place?.subject || !place.topic) return say(view, document, notAvailable('topic'));
  const educationLevelId = place.level?.id ?? '';
  const { total } = await showPages(view.querySelector('[data-list=lessons]'), document,
    page => catalogue.lessons({ educationLevelId, subjectId: place.subject.id, topicId: place.topic.id }, page),
    { card: lessonCard, none: 'No lesson on this topic yet.' });

  const slot = slots(view, document, 'place');
  write(slot('subject'), subjectIn(place));
  link(slot('subject'), subjectAddress(SUBJECT_LESSONS, { subjectId: place.subject.id, educationLevelId }));
  write(slot('crumb'), place.topic.name);
  write(slot('badge'), `Topic • ${levelAndSubject(place)}`);
  write(slot('title'), place.topic.name);
  write(slot('summary'), recorded(total));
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
  link(slot('meta'), subjectAddress(SUBJECT_LESSONS, lesson));
  text('topic', lesson.topic ? `Topic: ${lesson.topic}` : '');
  const topic = slot('topic');
  if (topic) {
    topic.hidden = !lesson.topicId;
    if (lesson.topicId) link(topic, address(TOPIC_LESSONS, { subjectId: lesson.subjectId, topicId: lesson.topicId, educationLevelId: lesson.educationLevelId }));
  }
  text('duration', lesson.duration);
  writeAccess(slot('access'), lesson.access);
  writePrice(slot('price'), lesson.price);
  offerPurchase(view, slot, 'lessons', lesson);
}
