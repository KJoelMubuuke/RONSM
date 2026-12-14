// Screen: the student's learning progress (FR-059 to FR-061, FR-014). Tested in test/learning/progress-screens.test.js.
import { element, write } from '../../shared/ui/elements.js';
import { detailsOf, playerOf } from './learning-elements.js';

const ROW = 'flex items-center justify-between gap-gutter-sm p-gutter-sm rounded border border-outline-subtle';
const ACTION = 'shrink-0 inline-flex items-center justify-center min-h-[44px] px-gutter-md rounded border border-secondary-blue text-secondary-blue hover:bg-surface-blue-tint font-label text-label-lg';

function row(document, title, about, action, href) {
  const line = element(document, 'div', ROW);
  const words = element(document, 'div', 'min-w-0');
  words.append(
    element(document, 'p', 'font-title text-title-sm text-on-surface', title),
    element(document, 'p', 'font-body text-body-sm text-text-muted', about.filter(Boolean).join(' • ')));
  const go = element(document, 'a', ACTION, action);
  go.setAttribute('href', href);
  line.append(words, go);
  return line;
}

/** FR-014, FR-061: how far a lesson got, in words, and what the player does with it. */
function stateOf({ completed, percent, resumeAt }) {
  if (completed) return ['Completed', 'Watch Again'];
  if (percent > 0) return [`${percent}% complete`, 'Resume'];
  return ['Started', resumeAt > 0 ? 'Resume' : 'Watch'];
}

function rows(list, document, items, line, none) {
  list.replaceChildren(...(items.length ? items.map(item => line(document, item))
    : [element(document, 'p', 'font-body text-body-md text-text-muted', none)]));
}

/** FR-059 to FR-061: the counts, the lessons with how far each got, and the other resources opened. */
export async function bindLearningProgress(view, { progress, document }) {
  const overview = await progress.overview();
  const slot = name => view.querySelector(`[data-progress=${name}]`);
  write(slot('opened'), String(overview.opened));
  write(slot('completed'), `${overview.completed} / ${overview.opened}`);
  write(slot('saved'), String(overview.saved));

  rows(view.querySelector('[data-list=lessons]'), document, overview.lessons, (doc, lesson) => {
    const [state, action] = stateOf(lesson.progress);
    return row(doc, lesson.title, [lesson.place, state, `Last opened ${lesson.opened}`], action, playerOf(lesson));
  }, 'No lessons watched yet. Open a lesson from the catalogue to start.');

  rows(view.querySelector('[data-list=others]'), document, overview.others,
    (doc, item) => row(doc, item.title, [item.noun, item.place, `Last opened ${item.opened}`], 'Open', detailsOf(item)),
    'Nothing else opened yet.');
}
