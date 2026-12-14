// Screens: Help and Support (FR-052, FR-071), and the administrators' Support Requests and Feedback Management
// queues (FR-072, SRS 14.1). Tested in test/support/support-screens.test.js.
import { element } from '../../shared/ui/elements.js';
import { onSubmit, showMessage } from '../../shared/ui/forms.js';

const CARD = 'p-gutter-md rounded-lg border border-outline-subtle bg-surface-card flex flex-col gap-gutter-xs';
const MUTED = 'font-body text-body-sm text-text-muted';

function card(document, request, extra = []) {
  const box = element(document, 'article', CARD);
  box.append(
    element(document, 'p', 'font-label text-label-md text-secondary-blue', [request.ref, request.from, request.categoryName, request.statusName, request.submitted].filter(Boolean).join(' • ')),
    element(document, 'p', 'font-body text-body-md text-on-surface', request.message),
    ...extra);
  return box;
}

function show(list, document, items, line, none) {
  list.replaceChildren(...(items.length ? items.map(item => line(item)) : [element(document, 'p', MUTED, none)]));
}

/** FR-052, FR-071: the request form, and the student's requests with the answers they got. */
/** @param guideId the guide the form was opened from (FR-052), or null */
export async function bindHelpAndSupport(view, { support, guideId = null, document }) {
  const form = view.querySelector('form[data-form=support-request]');
  const list = view.querySelector('[data-list=my-requests]');
  form.querySelector('[name=category]').replaceChildren(...support.categoriesFor(guideId).map(category => {
    const option = element(document, 'option', undefined, category.name);
    option.setAttribute('value', category.value);
    return option;
  }));
  const refresh = async () => show(list, document, await support.mine(), request => card(document, request,
    request.resolution ? [element(document, 'p', 'font-body text-body-sm text-on-surface-green', `Answer: ${request.resolution}`)] : []),
  'No requests yet.');
  onSubmit(form, async ({ category, message }) => {
    await support.submit({ category, message, guideId });
    showMessage(form, 'Sent. An administrator will answer here.', document, 'success');
    await refresh();
  }, document);
  await refresh();
}

/** FR-072, SRS 14.1: the open requests of one queue (support or feedback), each resolved with a note. */
export async function bindSupportQueue(view, { support, kind, document }) {
  const list = view.querySelector('[data-list=requests]');
  const refresh = async () => show(list, document, await support.queue(kind), request => {
    const form = element(document, 'form', 'flex flex-wrap gap-gutter-xs mt-gutter-xs');
    const note = element(document, 'input', 'flex-1 min-w-[12rem] min-h-[44px] px-3 rounded border border-outline-subtle');
    note.setAttribute('name', 'note');
    note.setAttribute('aria-label', `What was done about ${request.ref}`);
    note.setAttribute('placeholder', 'What was done');
    const send = element(document, 'button', 'min-h-[44px] px-gutter-md rounded bg-primary text-on-primary font-label text-label-lg', 'Resolve');
    send.setAttribute('type', 'submit');
    form.append(note, send);
    onSubmit(form, async values => {
      await support.resolve(request.id, values.note);
      await refresh();
    }, document);
    return card(document, request, [form]);
  }, 'Nothing waiting. Every request has been answered.');
  await refresh();
}
