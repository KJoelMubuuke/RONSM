// The parts the payment screens share: a payment's status as a coloured pill (SRS 12.3) and table cells.
import { element } from '../../shared/ui/elements.js';

const STATUS_COLOURS = {
  COMPLETED: 'bg-primary-green text-on-primary-green',
  PENDING: 'bg-surface-blue-tint text-on-surface-blue-tint',
  INITIATED: 'bg-surface-blue-tint text-on-surface-blue-tint',
  FAILED: 'bg-error text-on-error',
  CANCELLED: 'bg-surface-neutral-tint text-on-surface-neutral-tint',
  REFUNDED: 'bg-surface-neutral-tint text-on-surface-neutral-tint',
};

export function statusPill(document, { status, statusLabel }) {
  return element(document, 'span', `inline-block px-2 py-0.5 rounded-full font-label text-label-sm whitespace-nowrap ${STATUS_COLOURS[status] ?? ''}`, statusLabel);
}

/** A table cell holding text or elements. */
export function cell(document, content, className = 'p-gutter-md font-body text-body-md text-on-surface') {
  const made = element(document, 'td', className);
  if (typeof content === 'string') made.textContent = content;
  else if (content) made.append(content);
  return made;
}

/** A link with its text. */
export function linkTo(document, href, text, className = 'font-label text-label-lg text-primary hover:underline') {
  const made = element(document, 'a', className, text);
  made.setAttribute('href', href);
  return made;
}

/** The one row of an empty table, saying why it is empty. */
export function emptyRow(document, columns, text) {
  const row = element(document, 'tr');
  const only = cell(document, text, 'p-gutter-md font-body text-body-md text-text-muted');
  only.setAttribute('colspan', String(columns));
  row.append(only);
  return row;
}
