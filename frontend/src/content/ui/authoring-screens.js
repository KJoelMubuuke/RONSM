// Screen binders: adding content (FR-018, FR-027, FR-037, FR-039, FR-049, SRS 9.3, 14.2, 16.1). Each form classifies
// the resource in the curriculum and takes its files, its origin and attribution, and where it applies its access
// and price; sending it uploads the files and submits the resource for review.
import { onSubmit, showMessage } from '../../shared/ui/forms.js';
import { fill } from './content-elements.js';

/**
 * What every Add form does. Gives a promise for the filled form.
 *
 * @param add   the use case: (the form's fields, its chosen files by input name) => { title }
 * @param after   extra filling, run when the form is first shown, after the class or subject changes, and after a reset
 * @param noTopic the first topic choice: none, or a request to choose one where a topic is required
 */
function bindAddForm(form, { catalogue, document }, add, { after = async () => {}, noTopic = 'No topic' } = {}) {
  const field = name => form.querySelector(`[name=${name}]`);
  const refill = refiller(document);
  const price = form.querySelector('[data-part=price]');
  const showPrice = () => {
    if (price && field('access')) price.hidden = field('access').value !== 'PREMIUM';
  };
  const fillTopics = () => refill(field('topicId'), noTopic, () => catalogue.topicsOf(field('subjectId').value));
  const chosenFiles = () => Object.fromEntries([...form.querySelectorAll('input[type=file]')].map(input => [input.name, input.files?.[0] ?? null]));

  field('access')?.addEventListener('change', showPrice);
  field('subjectId').addEventListener('change', async () => { await fillTopics(); await after(); });
  field('educationLevelId').addEventListener('change', () => after());
  onSubmit(form, async fields => {
    const added = await add(fields, chosenFiles());
    form.reset?.();
    showPrice();
    await fillTopics();
    await after();
    showMessage(form, `“${added.title}” was submitted for review.`, document, 'success');
  }, document);

  return (async () => {
    const { levels, subjects } = await catalogue.choices();
    fill(field('educationLevelId'), document, 'Choose a class', levels, level => `${level.name} (${level.code})`);
    fill(field('subjectId'), document, 'Choose a subject', subjects);
    await fillTopics();
    await after();
    showPrice();
  })();
}

/**
 * Fills a select from an answer that may come late: an answer to an earlier choice is ignored once a later one was
 * asked for, and the chosen item stays chosen if the new list still offers it.
 */
function refiller(document) {
  const latest = new Map();
  return async (select, first, load, label) => {
    const asked = (latest.get(select) ?? 0) + 1;
    latest.set(select, asked);
    const items = await load();
    if (latest.get(select) !== asked) return;
    const chosen = select.value;
    fill(select, document, first, items, label);
    if (items.some(item => item.id === chosen)) select.value = chosen;
  };
}

/** FR-027 */
export const bindAddMaterial = (form, { authoring, catalogue, document }) =>
  bindAddForm(form, { catalogue, document }, (fields, files) => authoring.addMaterial(fields, files));

/** FR-018; a lesson must be classified under a topic. */
export const bindAddLesson = (form, { authoring, catalogue, document }) =>
  bindAddForm(form, { catalogue, document }, (fields, files) => authoring.addLesson(fields, files), { noTopic: 'Choose a topic' });

/** FR-037 */
export const bindAddPaper = (form, { authoring, catalogue, document }) =>
  bindAddForm(form, { catalogue, document }, (fields, files) => authoring.addPaper(fields, files));

/** FR-039: the published papers of the chosen class and subject are offered, to link the one the guide solves. */
export function bindAddGuide(form, { authoring, catalogue, document }) {
  const field = name => form.querySelector(`[name=${name}]`);
  const refill = refiller(document);
  const fillPapers = () => refill(field('questionPaperId'), 'No linked paper',
    () => catalogue.papers({ educationLevelId: field('educationLevelId').value, subjectId: field('subjectId').value }), paper => paper.title);
  return bindAddForm(form, { catalogue, document }, (fields, files) => authoring.addGuide(fields, files), { after: fillPapers });
}
