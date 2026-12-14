// Screen binders: reviewing and publishing content (SRS 4.3, 6.10, 14.1, 16.1, 16.2, FR-019, FR-038, FR-047, FR-049,
// FR-057). The queue lists what waits for review and what waits to be published; the review page shows one item with
// its checklist and the steps its status allows; the request-changes page sends a submission back to its creator as a
// draft. The published list features items or archives them; the archived list shows what was withdrawn.
import { onSubmit, showMessage } from '../../shared/ui/forms.js';
import { address, element, found, accessBadge, link, notAvailable, say, slots, write, writeAccess } from './content-elements.js';

export const APPROVAL = '/content/pages/admin-approval-details/ContentApprovalDetails.html';
export const CHANGES = '/content/pages/admin-request-changes/ContentRejection.html';
/** FR-051: the kinds with an edit screen. */
export const EDITS = { LESSON: '/content/pages/admin-edit-lesson/EditLesson.html', PREMIUM_GUIDE: '/content/pages/admin-edit-guide/EditPremiumGuide.html' };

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

/** Free or premium, and the price if it has one. */
function accessCell(document, item) {
  const access = element(document, 'div', 'flex flex-col items-start gap-1');
  access.append(accessBadge(document, item.access));
  if (item.price) access.append(element(document, 'span', 'font-body text-body-sm text-text-muted tabular-nums', item.price));
  return access;
}

/** One row: the item and its kind, class and subject, access and price, when it last changed, and Review. */
function queueRow(document, item) {
  const title = element(document, 'a', 'font-label text-label-lg text-primary hover:underline', item.title);
  link(title, reviewAddress(item));
  const action = element(document, 'a', 'inline-flex items-center justify-center min-h-[40px] px-gutter-md rounded bg-primary text-on-primary hover:bg-secondary-blue font-label text-label-md whitespace-nowrap', 'Review');
  link(action, reviewAddress(item));
  const row = element(document, 'tr', 'border-t border-outline-subtle');
  row.append(
    cell(document, title, element(document, 'span', 'block font-body text-body-sm text-text-muted', item.typeLabel)),
    cell(document, element(document, 'span', 'font-body text-body-md', placeOf(item))),
    cell(document, accessCell(document, item)),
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

/** A small rounded label. */
const pill = (document, text, colours) => element(document, 'span', `inline-flex px-2 py-0.5 rounded-full font-label text-label-sm whitespace-nowrap ${colours}`, text);

function rowButton(document, text, colours) {
  const button = element(document, 'button', `inline-flex items-center justify-center min-h-[40px] px-gutter-md rounded border font-label text-label-md whitespace-nowrap disabled:opacity-50 ${colours}`, text);
  button.setAttribute('type', 'button');
  return button;
}

/** One row: the item and its kind, class and subject, the day it was published, whether it is featured, and its steps. */
function publishedRow(document, item, { feature, archive }) {
  const title = element(document, 'a', 'font-label text-label-lg text-primary hover:underline', item.title);
  link(title, reviewAddress(item));
  const status = element(document, 'div', 'flex flex-wrap gap-1');
  status.append(pill(document, item.statusLabel, 'bg-surface-green text-primary-green'));
  if (item.featured) status.append(pill(document, 'Featured', 'bg-surface-blue-tint text-secondary-blue'));
  const featuring = rowButton(document, item.featured ? 'Stop featuring' : 'Feature', 'border-outline-subtle text-primary hover:bg-surface');
  const archiving = rowButton(document, 'Archive', 'border-outline-subtle text-error hover:bg-surface-exit');
  const buttons = [featuring, archiving];
  featuring.addEventListener('click', () => feature(item, buttons));
  archiving.addEventListener('click', () => archive(item, buttons));
  const actions = element(document, 'div', 'flex flex-wrap gap-gutter-sm');
  actions.append(...buttons);
  const row = element(document, 'tr', 'border-t border-outline-subtle');
  row.append(
    cell(document, title, element(document, 'span', 'block font-body text-body-sm text-text-muted', item.typeLabel)),
    cell(document, element(document, 'span', 'font-body text-body-md', placeOf(item))),
    cell(document, element(document, 'span', 'font-body text-body-sm text-text-muted whitespace-nowrap', item.published)),
    cell(document, status),
    cell(document, actions));
  return row;
}

/**
 * SRS 6.10, FR-057: what students can find now; each item can be featured on the home screen, or no longer.
 * SRS 4.3, FR-047: or archived, after the administrator confirms, because it cannot be undone. Gives a promise for the
 * filled list.
 */
export async function bindPublishedContent(view, { review, document, confirm }) {
  const list = view.querySelector('[data-list=published]');

  async function show() {
    let items;
    try {
      items = await review.published();
    } catch (error) {
      list.replaceChildren(lineRow(document, error.message, 'text-error'));
      return;
    }
    list.replaceChildren(...(items.length ? items.map(item => publishedRow(document, item, steps)) : [lineRow(document, 'Nothing is published yet.')]));
  }

  /** Runs one step with the row's buttons disabled, then shows the list again with what changed. */
  async function run(buttons, step, done) {
    for (const button of buttons) button.disabled = true;
    try {
      await step();
    } catch (error) {
      for (const button of buttons) button.disabled = false;
      showMessage(view, error.message, document);
      return;
    }
    await show();
    showMessage(view, done, document, 'success');
  }

  const steps = {
    feature: (item, buttons) => run(buttons, () => review.setFeatured(item, !item.featured),
      item.featured ? `“${item.title}” is no longer featured.` : `“${item.title}” is featured on the home screen.`),
    archive: (item, buttons) => {
      if (!confirm(`Archive “${item.title}”? Students can no longer find or open it, except those who bought it. It cannot be published again.`)) return undefined;
      return run(buttons, () => review.archive(item), `“${item.title}” is archived. It is listed under Archived Content.`);
    },
  };

  await show();
}

/** One archived item: its title, kind, class and subject, and the day it was archived. */
function archivedCard(document, item) {
  const title = element(document, 'a', 'font-title text-title-md text-primary hover:underline', item.title);
  link(title, reviewAddress(item));
  const text = element(document, 'div', 'flex flex-col gap-1 min-w-0');
  text.append(title,
    element(document, 'p', 'font-body text-body-sm text-text-muted', [item.typeLabel, placeOf(item)].filter(Boolean).join(' • ')),
    element(document, 'p', 'font-body text-body-sm text-text-muted', `Archived on ${item.archived}`));
  const card = element(document, 'div', 'bg-surface-card border border-outline-subtle rounded-lg p-gutter-lg flex items-center justify-between gap-gutter-md');
  card.append(text, pill(document, item.statusLabel, 'bg-surface-neutral-tint text-on-surface-neutral-tint'));
  return card;
}

/** SRS 4.3, FR-047: what was withdrawn; those who bought it keep it (A-18). Gives a promise for the filled list. */
export async function bindArchivedContent(view, { review, document }) {
  const list = view.querySelector('[data-list=archived]');
  let items;
  try {
    items = await review.archived();
  } catch (error) {
    list.replaceChildren(element(document, 'p', 'font-body text-body-md text-error', error.message));
    return;
  }
  list.replaceChildren(...(items.length
    ? items.map(item => archivedCard(document, item))
    : [element(document, 'p', 'font-body text-body-md text-text-muted', 'Nothing is archived.')]));
}

// ---- Management lists ----

const NONE = { LESSON: 'No lessons yet.', ACADEMIC_MATERIAL: 'No academic materials yet.', QUESTION_PAPER: 'No question papers yet.', PREMIUM_GUIDE: 'No premium guides yet.' };
const STATUS_COLOURS = {
  PUBLISHED: 'bg-surface-green text-primary-green',
  SUBMITTED_FOR_REVIEW: 'bg-surface-blue-tint text-secondary-blue',
  APPROVED: 'bg-surface-blue-tint text-secondary-blue',
};
/** The columns between the title and the status, as each kind's design shows them. */
const MIDDLE = {
  LESSON: ['place', 'access'],
  ACADEMIC_MATERIAL: ['materialType', 'place'],
  QUESTION_PAPER: ['place', 'access'],
  PREMIUM_GUIDE: ['paper', 'price'],
};
const waitsForReview = item => item.status === 'SUBMITTED_FOR_REVIEW' || item.status === 'APPROVED';

function middleCell(document, item, column) {
  const text = text => element(document, 'span', 'font-body text-body-md', text);
  switch (column) {
    case 'place': return text(placeOf(item));
    case 'access': return accessCell(document, item);
    case 'materialType': return text(item.materialType ?? '');
    case 'paper': return text(item.paper ?? 'No linked paper');
    case 'price': return text(item.price ?? 'No price yet');
    default: return text('');
  }
}

/**
 * One row: the title with a lesson's length or a paper's examination and year, the kind's own columns, the status
 * and whether it is featured, View or Review, and Edit for the kinds with an edit screen while not archived. A
 * content creator's rows lead nowhere: those pages are for administrators.
 */
function managedRow(document, item, type, own) {
  const title = own
    ? element(document, 'span', 'font-label text-label-lg text-primary', item.title)
    : element(document, 'a', 'font-label text-label-lg text-primary hover:underline', item.title);
  if (!own) link(title, reviewAddress(item));
  const titleCell = [title];
  const detail = [item.duration, item.examinationType, item.year].filter(Boolean).join(' • ');
  if (detail) titleCell.push(element(document, 'span', 'block font-body text-body-sm text-text-muted', detail));
  const status = element(document, 'div', 'flex flex-wrap gap-1');
  status.append(pill(document, item.statusLabel, STATUS_COLOURS[item.status] ?? 'bg-surface-neutral-tint text-on-surface-neutral-tint'));
  if (item.featured) status.append(pill(document, 'Featured', 'bg-surface-blue-tint text-secondary-blue'));
  const actions = [];
  if (!own) {
    const action = element(document, 'a', 'inline-flex items-center justify-center min-h-[40px] px-gutter-md rounded border border-outline-subtle text-primary hover:bg-surface font-label text-label-md whitespace-nowrap', waitsForReview(item) ? 'Review' : 'View');
    link(action, reviewAddress(item));
    actions.push(action);
    if (EDITS[type] && item.status !== 'ARCHIVED') {
      const edit = element(document, 'a', 'inline-flex items-center justify-center min-h-[40px] px-gutter-md rounded border border-outline-subtle text-primary hover:bg-surface font-label text-label-md whitespace-nowrap', 'Edit');
      link(edit, address(EDITS[type], { kind: item.kind, id: item.id }));
      actions.push(edit);
    }
  }
  const actionBox = element(document, 'div', 'flex flex-wrap gap-gutter-sm');
  actionBox.append(...actions);
  const row = element(document, 'tr', 'border-t border-outline-subtle');
  row.append(
    cell(document, ...titleCell),
    ...MIDDLE[type].map(column => cell(document, middleCell(document, item, column))),
    cell(document, status),
    cell(document, actionBox));
  return row;
}

/**
 * SRS 6.10, 14.1: every item of one kind, in any status, each leading to its page. SRS 4.2: a content creator (own)
 * sees their own work. Gives a promise for the filled list.
 */
export async function bindManagement(view, { review, type, own, document }) {
  const list = view.querySelector('[data-list=manage]');
  let items;
  try {
    items = await review.manage(type, { own });
  } catch (error) {
    list.replaceChildren(lineRow(document, error.message, 'text-error'));
    return;
  }
  list.replaceChildren(...(items.length ? items.map(item => managedRow(document, item, type, own)) : [lineRow(document, NONE[type])]));
}
