// The parts the content screens are built from: the shared ones (shared/ui/elements.js), badges, places and the
// catalogue filters.
import { onSubmit, fieldsOf } from '../../shared/ui/forms.js';
import { address, element, link } from '../../shared/ui/elements.js';

export { accessBadge, address, element, found, link, notAvailable, say, slots, write } from '../../shared/ui/elements.js';

/** An address of a page about one subject, for one class or every class. */
export const subjectAddress = (path, { subjectId, educationLevelId }) => address(path, { subjectId, educationLevelId });

/** '3 recorded lessons', '1 recorded lesson', or what to say when there are none. */
export const counted = (count, noun, none) => (count === 0 ? none : `${count} ${noun}${count === 1 ? '' : 's'}`);

/** 'Physics (S4)', or 'Physics' for every class. */
export const subjectIn = ({ subject, level }) => (level ? `${subject.name} (${level.code})` : subject.name);
/** 'S4 Physics', or 'Physics' for every class. */
export const levelAndSubject = ({ subject, level }) => [level?.code, subject.name].filter(Boolean).join(' ');

/** The access slot of a details page: the same words and colours as the badge. */
export function writeAccess(slot, access) {
  if (!slot) return;
  slot.textContent = access === 'PREMIUM' ? 'PREMIUM' : 'FREE';
  slot.className = `px-2 py-0.5 rounded-full font-label text-label-sm ${access === 'PREMIUM' ? 'bg-primary text-on-primary' : 'bg-primary-green text-on-primary-green'}`;
}

/** FR-044, SRS 12.1: a premium resource's page leads to buying it (the payment screens are commerce's). */
export function offerPurchase(view, slot, kind, item) {
  const premium = item.access === 'PREMIUM' && Boolean(item.price);
  const part = view.querySelector('[data-part=buy]');
  if (part) part.hidden = !premium;
  if (premium) link(slot('buy'), address('/commerce/pages/purchase-confirmation/PurchaseConfirmation.html', { kind, id: item.id }));
}

/** The price slot of a details page, hidden when the resource is free. */
export function writePrice(slot, price) {
  if (!slot) return;
  slot.textContent = price ? `Price: ${price}` : '';
  slot.hidden = !price;
}

function option(document, value, text) {
  const made = element(document, 'option', '', text);
  made.value = value;
  return made;
}

/** Puts the items in a select, after a first choice with no value, which becomes the chosen one. */
export function fill(select, document, first, items, label = item => item.name) {
  select.replaceChildren(option(document, '', first), ...items.map(item => option(document, item.id, label(item))));
  select.value = '';
}

/** Which showing of a list is the latest, so an answer that comes late never replaces a newer one. */
const showings = new WeakMap();
const acrossTheGrid = (document, ...nodes) => {
  const row = element(document, 'div', 'col-span-full flex flex-col items-center gap-gutter-sm');
  row.append(...nodes);
  return row;
};

/**
 * NFR-002, A-48: shows a list a page at a time. While more follow, it ends with how many are shown and "Show more".
 * Gives the first page, or null when a newer showing of the same list has started since.
 *
 * @param load gives page n (from 1) as { items, total, more }
 * @param frame puts a message or the button in the list's own shape: across a grid, or in a table's row
 */
export async function showPages(list, document, load, { card, none, frame = acrossTheGrid }) {
  const showing = {};
  showings.set(list, showing);
  const outdated = () => showings.get(list) !== showing;
  const muted = text => element(document, 'p', 'font-body text-body-md text-text-muted', text);
  let shown = 0;

  function add({ items, total, more }, page) {
    const cards = items.map(item => card(document, item));
    shown += items.length;
    list.append(...cards);
    if (!more) return cards;
    const note = muted(`Showing ${shown} of ${total}`);
    const button = element(document, 'button', 'inline-flex items-center justify-center min-h-[44px] px-gutter-lg rounded border border-secondary-blue text-secondary-blue hover:bg-surface-blue-tint disabled:opacity-60 font-label text-label-lg', 'Show more');
    button.setAttribute('type', 'button');
    const end = frame(document, note, button);
    button.addEventListener('click', async () => {
      button.disabled = true;
      try {
        const next = await load(page + 1);
        if (outdated()) return;
        end.remove();
        const [first] = add(next, page + 1);
        first?.querySelector('a')?.focus?.({ preventScroll: true }); // the button is gone; keep the keyboard's place
      } catch (error) {
        note.textContent = error.message;
        button.disabled = false;
      }
    });
    list.append(end);
    return cards;
  }

  let first;
  try {
    first = await load(1);
  } catch (error) {
    if (outdated()) return null;
    throw error;
  }
  if (outdated()) return null;
  list.replaceChildren();
  if (first.total === 0) list.append(frame(document, muted(none)));
  else add(first, 1);
  return first;
}

/** The filters a catalogue form may have, besides the class, subject and keyword that every one has. */
const CHOICES = ['educationLevelId', 'topicId', 'access', 'materialType', 'year', 'examinationType'];

/**
 * FR-010, FR-011, FR-021, FR-031 to FR-033, FR-040, SRS 8.2, 8.3: a catalogue's filters and its cards. The form
 * starts at the student's class (FR-005), offers the chosen subject's topics if it has a topic filter, and the years
 * of the published papers if it has a year filter. Choosing a filter or searching lists again, without reloading.
 * Gives a promise for the first showing.
 *
 * @param listing the use case that lists, given the form's fields
 */
export function bindFilters({ filters, list }, { catalogue, document, listing, card, none }) {
  const field = name => filters.querySelector(`[name=${name}]`);

  async function show() {
    const chosen = fieldsOf(filters); // the pages that follow keep the choices of the first
    await showPages(list, document, page => listing(chosen, page), { card, none });
  }
  const showing = action => async () => {
    try {
      await action();
    } catch (error) {
      list.replaceChildren(element(document, 'p', 'col-span-full font-body text-body-md text-error', error.message));
    }
  };

  async function fillTopics() {
    if (!field('topicId')) return;
    fill(field('topicId'), document, 'All topics', await catalogue.topicsOf(field('subjectId').value));
    field('topicId').value = '';
  }

  field('subjectId').addEventListener('change', showing(async () => { await fillTopics(); await show(); }));
  for (const name of CHOICES) field(name)?.addEventListener('change', showing(show));
  onSubmit(filters, show, document);

  return (async () => {
    const { levels, subjects, levelId } = await catalogue.choices();
    fill(field('educationLevelId'), document, 'All classes', levels, level => `${level.name} (${level.code})`);
    field('educationLevelId').value = levelId;
    fill(field('subjectId'), document, 'All subjects', subjects);
    if (field('year')) {
      const years = await catalogue.paperYears();
      fill(field('year'), document, 'All years', years.map(year => ({ id: String(year), name: String(year) })));
    }
    await fillTopics();
    await show();
  })();
}
