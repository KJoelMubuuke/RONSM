// The parts every content screen is built from: elements made as text (nothing from the API is read as HTML),
// addresses, badges, the "not available" message and the catalogue filters.
import { onSubmit, fieldsOf } from '../../shared/ui/forms.js';

export const notAvailable = what => `This ${what} is not available. It may have been removed, or the link is incomplete.`;

export function element(document, tag, className, text) {
  const made = document.createElement(tag);
  if (className) made.className = className;
  if (text !== undefined) made.textContent = text;
  return made;
}

/** A page's address with the given query, leaving out the parts that are empty. */
export function address(path, query) {
  const search = new URLSearchParams();
  for (const [name, value] of Object.entries(query)) if (value) search.append(name, value);
  const text = search.toString();
  return text ? `${path}?${text}` : path;
}

/** An address of a page about one subject, for one class or every class. */
export const subjectAddress = (path, { subjectId, educationLevelId }) => address(path, { subjectId, educationLevelId });

/** Finds a page's slot in the view, or above it (the breadcrumb is outside the view). */
export const slots = (view, document, key) => name => view.querySelector(`[data-${key}=${name}]`) ?? document.querySelector(`[data-${key}=${name}]`);
export const write = (found, value) => { if (found) found.textContent = value; };
export const link = (found, href) => { if (found) found.setAttribute('href', href); };
export const say = (view, document, text) => view.replaceChildren(element(document, 'p', 'font-body text-body-lg text-on-surface', text));

/** '3 recorded lessons', '1 recorded lesson', or what to say when there are none. */
export const counted = (count, noun, none) => (count === 0 ? none : `${count} ${noun}${count === 1 ? '' : 's'}`);

/** 'Physics (S4)', or 'Physics' for every class. */
export const subjectIn = ({ subject, level }) => (level ? `${subject.name} (${level.code})` : subject.name);
/** 'S4 Physics', or 'Physics' for every class. */
export const levelAndSubject = ({ subject, level }) => [level?.code, subject.name].filter(Boolean).join(' ');

/** Something the API cannot find (404), or a malformed id in the link (400), is null: the page says it is missing. */
export async function found(load) {
  try {
    return await load();
  } catch (error) {
    if (error.status === 404 || error.status === 400) return null;
    throw error;
  }
}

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
