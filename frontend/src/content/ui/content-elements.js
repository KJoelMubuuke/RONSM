// The parts the content screens are built from: the shared ones (shared/ui/elements.js), badges, places and the
// catalogue filters.
import { onSubmit, fieldsOf } from '../../shared/ui/forms.js';
import { address, element, link } from '../../shared/ui/elements.js';

export { address, element, found, link, notAvailable, say, slots, write } from '../../shared/ui/elements.js';

/** An address of a page about one subject, for one class or every class. */
export const subjectAddress = (path, { subjectId, educationLevelId }) => address(path, { subjectId, educationLevelId });

/** '3 recorded lessons', '1 recorded lesson', or what to say when there are none. */
export const counted = (count, noun, none) => (count === 0 ? none : `${count} ${noun}${count === 1 ? '' : 's'}`);

/** 'Physics (S4)', or 'Physics' for every class. */
export const subjectIn = ({ subject, level }) => (level ? `${subject.name} (${level.code})` : subject.name);
/** 'S4 Physics', or 'Physics' for every class. */
export const levelAndSubject = ({ subject, level }) => [level?.code, subject.name].filter(Boolean).join(' ');

/** FR-020, FR-028: FREE in green, PREMIUM in blue with a lock, as in the design. */
export function accessBadge(document, access) {
  if (access !== 'PREMIUM') return element(document, 'span', 'px-2 py-0.5 rounded-full bg-primary-green text-on-primary-green font-label text-label-sm', 'FREE');
  const badge = element(document, 'span', 'inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-primary text-on-primary font-label text-label-sm');
  const lock = element(document, 'span', 'material-symbols-outlined text-[13px]', 'lock');
  lock.setAttribute('aria-hidden', 'true');
  badge.append(lock, 'PREMIUM');
  return badge;
}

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

/** One card per item, or a line saying there is none. */
export function showCards(list, document, items, card, none) {
  if (items.length === 0) {
    list.replaceChildren(element(document, 'p', 'col-span-full font-body text-body-md text-text-muted', none));
    return;
  }
  list.replaceChildren(...items.map(item => card(document, item)));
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
    showCards(list, document, await listing(fieldsOf(filters)), card, none);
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
