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
  const price = form.querySelector('[data-part=price]');
  const showPrice = () => {
    if (price && field('access')) price.hidden = field('access').value !== 'PREMIUM';
  };
  const fillTopics = async () => fill(field('topicId'), document, noTopic, await catalogue.topicsOf(field('subjectId').value));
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
  const fillPapers = async () => {
    const papers = await catalogue.papers({ educationLevelId: field('educationLevelId').value, subjectId: field('subjectId').value });
    fill(field('questionPaperId'), document, 'No linked paper', papers, paper => paper.title);
  };
  return bindAddForm(form, { catalogue, document }, (fields, files) => authoring.addGuide(fields, files), { after: fillPapers });
}
