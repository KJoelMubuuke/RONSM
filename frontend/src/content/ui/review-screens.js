// Screen binders: reviewing content (SRS 6.10, 14.1, 16.1, 16.2, FR-019, FR-038, FR-049). The queue lists what waits
// for review and what waits to be published; the review page shows one item with its checklist and the steps its
// status allows; the request-changes page sends a submission back to its creator as a draft.
import { onSubmit, showMessage } from '../../shared/ui/forms.js';
import { address, element, found, accessBadge, link, notAvailable, say, slots, write, writeAccess } from './content-elements.js';

export const APPROVAL = '/content/pages/admin-approval-details/ContentApprovalDetails.html';
export const CHANGES = '/content/pages/admin-request-changes/ContentRejection.html';

const reviewAddress = item => address(APPROVAL, { kind: item.kind, id: item.id });
const placeOf = item => [item.level, item.subject].filter(Boolean).join(' ');

function cell(document, ...children) {
  const made = element(document, 'td', 'px-3 py-3 align-top');
  made.append(...children);
  return made;
}

function lineRow(document, text, className = 'text-text-muted') {
  const row = element(document, 'tr');
  const only = element(document, 'td', `px-3 py-4 font-body text-body-md ${className}`, text);
  only.setAttribute('colspan', '5');
  row.append(only);
  return row;
}

/** One row: the item and its kind, class and subject, access and price, when it last changed, and Review. */
function queueRow(document, item) {
  const title = element(document, 'a', 'font-label text-label-lg text-primary hover:underline', item.title);
  link(title, reviewAddress(item));
  const access = element(document, 'div', 'flex flex-col items-start gap-1');
  access.append(accessBadge(document, item.access));
  if (item.price) access.append(element(document, 'span', 'font-body text-body-sm text-text-muted tabular-nums', item.price));
  const action = element(document, 'a', 'inline-flex items-center justify-center min-h-[40px] px-gutter-md rounded bg-primary text-on-primary hover:bg-secondary-blue font-label text-label-md whitespace-nowrap', 'Review');
  link(action, reviewAddress(item));
  const row = element(document, 'tr', 'border-t border-outline-subtle');
  row.append(
    cell(document, title, element(document, 'span', 'block font-body text-body-sm text-text-muted', item.typeLabel)),
    cell(document, element(document, 'span', 'font-body text-body-md', placeOf(item))),
    cell(document, access),
    cell(document, element(document, 'span', 'font-body text-body-sm text-text-muted whitespace-nowrap', item.updated)),
    cell(document, action));
  return row;
}

/** SRS 14.1. Gives a promise for the filled lists. */
export async function bindReviewQueue({ waiting, approved }, { review, document }) {
  let queue;
  try {
    queue = await review.queue();
  } catch (error) {
    waiting.replaceChildren(lineRow(document, error.message, 'text-error'));
    return;
  }
  const show = (list, items, none) => list.replaceChildren(...(items.length ? items.map(item => queueRow(document, item)) : [lineRow(document, none)]));
  show(waiting, queue.waiting, 'Nothing is waiting for review.');
  show(approved, queue.approved, 'Nothing is waiting to be published.');
}

/**
 * SRS 6.10, 16.1, 16.2, FR-019, FR-038, FR-049: one item, the checklist for its kind, and the steps its status
 * allows: a submission is approved and published or sent back; an approved item is published. A checklist part that
 * does not apply is hidden and its boxes disabled, so the browser does not require them.
 */
export async function bindApprovalDetails(view, { review, kind, id, document }) {
  const load = () => review.item(kind, id);
  const first = await found(load);
  if (!first) {
    say(view, document, notAvailable('item'));
    return;
  }
  const slot = slots(view, document, 'review');
  const part = name => view.querySelector(`[data-part=${name}]`);
  const form = view.querySelector('form[data-form=approve]');
  const button = form?.querySelector('[type=submit]');
  const offer = (name, offered) => {
    const found = part(name);
    if (!found) return;
    found.hidden = !offered;
    for (const input of found.querySelectorAll('input')) input.disabled = !offered;
  };
  let current = first;

  function show(item) {
    current = item;
    write(slot('crumb'), item.title);
    write(slot('title'), item.title);
    write(slot('type'), item.typeLabel);
    write(slot('status'), item.statusLabel);
    write(slot('meta'), [item.subject, item.level].filter(Boolean).join(' • '));
    write(slot('topic'), item.topic ? `Topic: ${item.topic}` : '');
    if (slot('topic')) slot('topic').hidden = !item.topic;
    write(slot('facts'), [item.duration, item.materialType, item.examinationType, item.year && `Year ${item.year}`].filter(Boolean).join(' • '));
    write(slot('description'), item.description ?? '');
    writeAccess(slot('access'), item.access);
    write(slot('price'), item.price ?? (item.access === 'PREMIUM' ? 'No price yet' : 'Free'));
    write(slot('origin'), item.origin);
    write(slot('source'), item.source);
    write(slot('rights'), item.rightsConfirmed ? 'Confirmed' : 'Not confirmed yet');
    write(slot('paper'), item.paper ?? 'None linked');
    const guide = item.type === 'PREMIUM_GUIDE';
    if (part('paper-row')) part('paper-row').hidden = !guide;
    offer('guide-checks', guide); // SRS 16.2
    offer('paper-check', guide && Boolean(item.paper));
    offer('price', item.needsPrice); // FR-049
    const submitted = item.status === 'SUBMITTED_FOR_REVIEW';
    if (part('publish')) part('publish').hidden = !(submitted || item.status === 'APPROVED');
    if (button) button.textContent = submitted ? 'Approve & Publish' : 'Publish';
    if (part('changes')) {
      part('changes').hidden = !submitted;
      link(part('changes'), address(CHANGES, { kind, id }));
    }
  }

  show(first);
  if (form) {
    onSubmit(form, async fields => {
      await review.approveAndPublish(current, fields);
      show(await load());
      part('publish').hidden = false; // to show the message
      button.hidden = true;
      showMessage(form, `“${current.title}” is published.`, document, 'success');
    }, document);
  }
}

/** FR-019: only a submission waiting for review goes back; the API takes no note, so the page asks for none. */
export async function bindRequestChanges(view, { review, kind, id, document }) {
  const item = await found(() => review.item(kind, id));
  if (!item) {
    say(view, document, notAvailable('item'));
    return;
  }
  const slot = slots(view, document, 'review');
  write(slot('title'), item.title);
  write(slot('status'), item.statusLabel);
  const form = view.querySelector('form[data-form=request-changes]');
  if (item.status !== 'SUBMITTED_FOR_REVIEW') {
    form.hidden = true;
    write(slot('note'), `Only a submission waiting for review can be sent back. This one is ${item.statusLabel.toLowerCase()}.`);
    if (slot('note')) slot('note').hidden = false;
    return;
  }
  onSubmit(form, async () => {
    await review.requestChanges(kind, id);
    form.querySelector('[type=submit]').hidden = true;
    showMessage(form, `“${item.title}” went back to its creator as a draft.`, document, 'success');
  }, document);
}
