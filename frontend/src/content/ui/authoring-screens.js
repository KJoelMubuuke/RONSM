// Screen binders: adding content (FR-027, FR-049, SRS 9.3, 14.2, 16.1). The form classifies the resource in the
// curriculum, takes its file, its access and price, its origin and attribution; sending it uploads the file and
// submits the resource for review.
import { onSubmit, showMessage } from '../../shared/ui/forms.js';
import { fill } from './content-elements.js';

/** FR-027 */
export function bindAddMaterial(form, { authoring, catalogue, document }) {
  const field = name => form.querySelector(`[name=${name}]`);
  const price = form.querySelector('[data-part=price]');
  const showPrice = () => {
    if (price) price.hidden = field('access')?.value !== 'PREMIUM';
  };
  const fillTopics = async () => fill(field('topicId'), document, 'No topic', await catalogue.topicsOf(field('subjectId').value));

  field('access')?.addEventListener('change', showPrice);
  field('subjectId').addEventListener('change', fillTopics);
  onSubmit(form, async fields => {
    const added = await authoring.addMaterial(fields, field('file').files?.[0] ?? null);
    form.reset?.();
    showPrice();
    await fillTopics();
    showMessage(form, `“${added.title}” was submitted for review.`, document, 'success');
  }, document);

  return (async () => {
    const { levels, subjects } = await catalogue.choices();
    fill(field('educationLevelId'), document, 'Choose a class', levels, level => `${level.name} (${level.code})`);
    fill(field('subjectId'), document, 'Choose a subject', subjects);
    await fillTopics();
    showPrice();
  })();
}
