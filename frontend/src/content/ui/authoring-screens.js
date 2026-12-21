// Screen binders: adding and editing content (FR-018, FR-027, FR-037, FR-039, FR-049, FR-051, SRS 9.3, 14.2, 16.1,
// 16.2). Each Add form classifies the resource in the curriculum and takes its files, its origin and attribution, and
// where it applies its access and price; sending it uploads the files and submits the resource for review. An Edit
// form starts from the item as stored and saves the corrected details.
import { onSubmit, showMessage } from '../../shared/ui/forms.js';
import { fill, found, notAvailable, say, slots, write } from './content-elements.js';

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
    () => catalogue.papersToLink({ educationLevelId: field('educationLevelId').value, subjectId: field('subjectId').value }), paper => paper.title);
  return bindAddForm(form, { catalogue, document }, (fields, files) => authoring.addGuide(fields, files), { after: fillPapers });
}

/**
 * FR-051, SRS 16.2: the edit form of one lesson or guide, starting from the item as stored. FR-039: a guide shows the
 * paper it solves; FR-049: its price can change. SRS 14.2: a draft can be submitted for review once saved. Archived
 * content is read-only. Gives a promise for the filled form.
 */
export async function bindEditForm(view, { review, authoring, catalogue, kind, id, document }) {
  let item;
  try {
    item = await found(() => review.item(kind, id));
  } catch (error) {
    say(view, document, error.message);
    return;
  }
  if (!item) {
    say(view, document, notAvailable('item'));
    return;
  }
  const form = view.querySelector('form[data-form=edit]');
  const field = name => form.querySelector(`[name=${name}]`);
  const part = name => view.querySelector(`[data-part=${name}]`);
  const slot = slots(view, document, 'edit');
  const refill = refiller(document);
  const fillTopics = () => refill(field('topicId'), item.type === 'LESSON' ? 'Choose a topic' : 'No topic', () => catalogue.topicsOf(field('subjectId').value));

  function show(current) {
    item = current;
    write(slot('title'), current.title);
    write(slot('status'), current.statusLabel);
    write(slot('paper'), current.paper ?? 'None linked');
    const archived = current.status === 'ARCHIVED';
    form.hidden = archived;
    write(slot('note'), archived ? 'Archived content is read-only.' : '');
    if (slot('note')) slot('note').hidden = !archived;
    const draft = current.status === 'DRAFT';
    if (part('then')) part('then').hidden = !draft;
    if (field('then')) {
      field('then').value = '';
      field('then').disabled = !draft;
    }
  }

  const { levels, subjects } = await catalogue.choices();
  fill(field('educationLevelId'), document, 'Choose a class', levels, level => `${level.name} (${level.code})`);
  fill(field('subjectId'), document, 'Choose a subject', subjects);
  field('educationLevelId').value = item.fields.educationLevelId;
  field('subjectId').value = item.fields.subjectId;
  await fillTopics();
  for (const [name, value] of Object.entries(item.fields)) {
    if (field(name)) field(name).value = value;
  }
  show(item);

  field('subjectId').addEventListener('change', () => fillTopics());
  onSubmit(form, async fields => {
    const saved = await authoring.saveEdits(item, fields);
    show(await review.item(kind, id));
    showMessage(form, saved.submitted ? `“${saved.title}” was saved and submitted for review.` : `“${saved.title}” was saved.`, document, 'success');
  }, document);
}
