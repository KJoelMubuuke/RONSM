import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindStudentDashboard } from '../../src/learning/ui/home-screens.js';
import { el, fakeDocument } from '../dom.js';

const PLAYER = '/learning/pages/video-lesson-player/VideoLessonPlayer.html';
const LESSONS = '/content/pages/lessons-catalogue/LessonsCatalogue.html';
const SUBJECT_LESSONS = '/content/pages/subject-lessons/SubjectLessons.html';
const SETUP = '/accounts/pages/student-profile-setup/StudentProfileSetup.html';

const described = (changes = {}) => ({
  type: 'LESSON', kind: 'lessons', id: 'les-1', noun: 'Lesson', title: 'Solving quadratic equations',
  subject: 'Mathematics', level: 'S4', place: 'Mathematics • S4', duration: '42 mins', access: 'FREE', price: null,
  detail: '42 mins', ...changes,
});
const watching = described({ progress: { percent: 68, label: '68%', completed: false, resumeAt: 1714 } });
const paper = described({ type: 'QUESTION_PAPER', kind: 'question-papers', id: 'pap-1', title: 'UCE Mathematics Paper 1 (2023)', detail: 'Past paper • 2023' });
const guide = described({ type: 'PREMIUM_GUIDE', kind: 'premium-guides', id: 'gui-1', title: 'Worked answers', access: 'PREMIUM', price: 'UGX 15,000', detail: '', paper: 'UCE Mathematics Paper 1 (2023)' });
const material = described({ type: 'ACADEMIC_MATERIAL', kind: 'materials', id: 'mat-1', title: 'Quadratic formula sheet', detail: 'Formula sheet' });

const overview = (changes = {}) => ({
  level: { id: 'l-4', code: 'S4', name: 'Senior Four' },
  subjects: [{ id: 's-1', name: 'Mathematics' }, { id: 's-2', name: 'Chemistry' }],
  watching: [watching], continueWith: watching,
  counts: { opened: 3, completed: 1 },
  papers: [paper], guides: [guide], lessons: [described()], materials: [material],
  ...changes,
});

function dashboard(home) {
  const list = name => el('div', { 'data-list': name });
  const badge = el('span', { 'data-home': 'level' });
  const view = el('main', { 'data-view': 'home' },
    el('span', { 'data-home': 'level' }),
    el('p', { 'data-part': 'choose', hidden: '' }, el('a', { 'data-home': 'choose' })),
    el('a', { 'data-home': 'continue' }),
    el('span', { 'data-home': 'opened' }), el('span', { 'data-home': 'completed' }),
    list('subjects'), list('watching'), list('papers'), list('guides'), list('lessons'), list('materials'));
  const document = fakeDocument(el('header', {}, badge), view);
  return {
    view,
    badges: () => document.querySelectorAll('[data-home=level]').map(found => found.text),
    slot: name => view.querySelector(`[data-home=${name}]`),
    list: name => view.querySelector(`[data-list=${name}]`),
    bind: () => bindStudentDashboard(view, { home: { overview: async () => home }, document }),
  };
}

const hrefOf = found => found.getAttribute('href');

test('the class shows in the top bar and the welcome, and nobody is asked to choose one (FR-005, SRS 8.1)', async () => {
  const screen = dashboard(overview());

  await screen.bind();

  assert.deepEqual(screen.badges(), ['S4 • Senior Four', 'S4 • Senior Four']);
  assert.equal(screen.view.querySelector('[data-part=choose]').hidden, true);
});

test('a student who chose no class is sent to choose one (FR-005)', async () => {
  const screen = dashboard(overview({ level: null }));

  await screen.bind();

  assert.deepEqual(screen.badges(), ['No class chosen', 'No class chosen']);
  assert.equal(screen.view.querySelector('[data-part=choose]').hidden, false);
  assert.equal(hrefOf(screen.slot('choose')), SETUP);
});

test('Continue Learning resumes the latest unfinished lesson, or opens the catalogue when there is none (FR-060, FR-014)', async () => {
  const resuming = dashboard(overview());
  const starting = dashboard(overview({ watching: [], continueWith: null }));

  await resuming.bind();
  await starting.bind();

  assert.deepEqual([resuming.slot('continue').text, hrefOf(resuming.slot('continue'))], ['Continue Learning', `${PLAYER}?id=les-1`]);
  assert.deepEqual([starting.slot('continue').text, hrefOf(starting.slot('continue'))], ['Browse Lessons', LESSONS]);
});

test('Continue Learning\'s words go in its label, so the play icon beside them stays', async () => {
  const screen = dashboard(overview());
  const label = el('span', { 'data-part': 'label' });
  screen.slot('continue').append(el('span', { 'aria-hidden': 'true' }), label);

  await screen.bind();

  assert.deepEqual([label.text, screen.slot('continue').textContent], ['Continue Learning', '']);
});

test('each subject leads to its lessons at the student\'s class, with no description made up (FR-010, FR-011)', async () => {
  const screen = dashboard(overview());

  await screen.bind();

  const cards = screen.list('subjects').children;
  assert.deepEqual(cards.map(card => card.querySelector('h3').text), ['Mathematics', 'Chemistry']);
  assert.equal(hrefOf(cards[0]), `${SUBJECT_LESSONS}?subjectId=s-1&educationLevelId=l-4`);
  assert.equal(cards[0].querySelectorAll('p').length, 0);
});

test('without a class, a subject leads to its lessons at every class', async () => {
  const screen = dashboard(overview({ level: null }));

  await screen.bind();

  assert.equal(hrefOf(screen.list('subjects').children[0]), `${SUBJECT_LESSONS}?subjectId=s-1`);
});

test('a lesson being watched shows where it sits, how far it got, and resumes in the player (FR-060, FR-014)', async () => {
  const screen = dashboard(overview());

  await screen.bind();

  const [card] = screen.list('watching').children;
  assert.match(card.text, /FREE/);
  assert.match(card.text, /Mathematics • S4/);
  assert.match(card.text, /Solving quadratic equations/);
  assert.equal(card.querySelector('[data-part=bar]').getAttribute('style'), 'width:68%');
  assert.equal(card.querySelector('[data-part=progress]').text, '68%');
  const resume = card.querySelector('a');
  assert.deepEqual([resume.text, hrefOf(resume)], ['Resume Lesson', `${PLAYER}?id=les-1`]);
});

test('a free paper says its type and year and opens its page, where it is read and downloaded (FR-030, FR-034, FR-035)', async () => {
  const screen = dashboard(overview());

  await screen.bind();

  const [card] = screen.list('papers').children;
  assert.match(card.text, /FREE/);
  assert.match(card.text, /UCE Mathematics Paper 1 \(2023\)/);
  assert.match(card.text, /Past paper • 2023/);
  const open = card.querySelector('a');
  assert.deepEqual([open.text, hrefOf(open)], ['View Paper', '/content/pages/question-paper-details/QuestionPaperDetails.html?id=pap-1']);
});

test('a guide shows its price and the paper it solves, and opens its page (FR-039, FR-041, FR-042)', async () => {
  const screen = dashboard(overview({ guides: [guide, { ...guide, id: 'gui-2', paper: null }] }));

  await screen.bind();

  const [linked, alone] = screen.list('guides').children;
  assert.match(linked.text, /PREMIUM/);
  assert.match(linked.text, /UGX 15,000/);
  assert.match(linked.text, /Linked paper: UCE Mathematics Paper 1 \(2023\)/);
  assert.doesNotMatch(alone.text, /Linked paper/);
  const open = linked.querySelector('a');
  assert.deepEqual([open.text, hrefOf(open)], ['View Guide', '/content/pages/premium-guide-details/PremiumGuideDetails.html?id=gui-1']);
});

test('the progress panel counts the lessons opened and completed (FR-059, FR-061)', async () => {
  const screen = dashboard(overview());

  await screen.bind();

  assert.deepEqual([screen.slot('opened').text, screen.slot('completed').text], ['3', '1 / 3']);
});

test('new lessons and recommended materials are one line each, leading to their pages (FR-057, FR-058)', async () => {
  const screen = dashboard(overview());

  await screen.bind();

  const [lesson] = screen.list('lessons').children;
  const [recommended] = screen.list('materials').children;
  assert.match(lesson.text, /Solving quadratic equations/);
  assert.match(lesson.text, /Mathematics • S4 • 42 mins/);
  assert.equal(hrefOf(lesson.querySelector('a')), '/content/pages/lesson-details/LessonDetails.html?id=les-1');
  assert.match(recommended.text, /Mathematics • S4 • Formula sheet/);
  assert.equal(hrefOf(recommended.querySelector('a')), '/content/pages/material-details/MaterialDetails.html?id=mat-1');
});

test('every empty section says so instead of showing sample cards', async () => {
  const screen = dashboard(overview({ subjects: [], watching: [], continueWith: null, papers: [], guides: [], lessons: [], materials: [] }));

  await screen.bind();

  for (const name of ['subjects', 'watching', 'papers', 'guides', 'lessons', 'materials']) {
    const [line] = screen.list(name).children;
    assert.equal(screen.list(name).children.length, 1, name);
    assert.match(line.text, /^No |yet/, name);
  }
});
