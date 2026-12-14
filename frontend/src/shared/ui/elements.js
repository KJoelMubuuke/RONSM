// The parts every screen is built from: elements made as text (nothing from the API is read as HTML), addresses,
// a page's slots, the "not available" case, the free or premium badge and a list of cards.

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

/** Finds a page's slot in the view, or above it (the breadcrumb is outside the view). */
export const slots = (view, document, key) => name => view.querySelector(`[data-${key}=${name}]`) ?? document.querySelector(`[data-${key}=${name}]`);
export const write = (found, value) => { if (found) found.textContent = value; };
export const link = (found, href) => { if (found) found.setAttribute('href', href); };
export const say = (view, document, text) => view.replaceChildren(element(document, 'p', 'font-body text-body-lg text-on-surface', text));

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

/** One card per item, or a line saying there is none. */
export function showCards(list, document, items, card, none) {
  if (items.length === 0) {
    list.replaceChildren(element(document, 'p', 'col-span-full font-body text-body-md text-text-muted', none));
    return;
  }
  list.replaceChildren(...items.map(item => card(document, item)));
}
