// Screens: academic materials, question papers and premium guides, each with a catalogue, a page per subject and a
// details page (SRS 6.3 to 6.5, 8.3, 8.4). A premium item's page leads to buying it (SRS 12.1).
import {
  element, address, subjectAddress, slots, write, link, say, counted, subjectIn, levelAndSubject, found, notAvailable,
  accessBadge, writeAccess, writePrice, offerPurchase, showPages, bindFilters,
} from './content-elements.js';

export const MATERIAL_DETAILS = '/content/pages/material-details/MaterialDetails.html';
export const MATERIALS_BY_SUBJECT = '/content/pages/materials-subject/MaterialsBySubject.html';
export const PAPER_DETAILS = '/content/pages/question-paper-details/QuestionPaperDetails.html';
export const PAPERS_BY_SUBJECT = '/content/pages/question-papers-subject/QuestionPapersBySubject.html';
export const GUIDE_DETAILS = '/content/pages/premium-guide-details/PremiumGuideDetails.html';
export const GUIDES_BY_SUBJECT = '/content/pages/premium-guides-subject/PremiumGuidesBySubject.html';

const materialLine = material => [material.materialType, material.updated && `Updated ${material.updated}`].filter(Boolean).join(' • ');
const paperLine = paper => [paper.examinationType, paper.year && `Year ${paper.year}`, paper.source && `Source: ${paper.source}`].filter(Boolean).join(' • ');

function button(document, text, href, filled = true) {
  const style = filled
    ? 'bg-primary text-on-primary hover:bg-secondary-blue'
    : 'border border-secondary-blue text-secondary-blue hover:bg-surface-blue-tint';
  const made = element(document, 'a', `flex-1 inline-flex items-center justify-center whitespace-nowrap min-h-[44px] px-gutter-md rounded font-label text-label-lg transition-colors duration-state-change ${style}`, text);
  made.setAttribute('href', href);
  return made;
}

/**
 * A card as in the design: subject and class (leading to the subject's page) with the access badge, the title, a
 * line of facts and the topic; below, the price if any and the actions.
 */
function card(document, item, { bySubject, line, actions }) {
  const article = element(document, 'article', 'bg-surface-card border border-outline-subtle rounded-lg p-gutter-lg shadow-sm flex flex-col justify-between gap-gutter-md');
  const top = element(document, 'div', 'flex flex-col gap-gutter-xs');
  const row = element(document, 'div', 'flex items-center justify-between gap-2');
  const where = element(document, 'a', 'font-label text-label-md text-secondary-blue hover:underline', [item.subject, item.level].filter(Boolean).join(' • '));
  where.setAttribute('href', subjectAddress(bySubject, item));
  row.append(where, accessBadge(document, item.access));
  top.append(row, element(document, 'h3', 'font-title text-title-md text-on-surface', item.title));
  if (line) top.append(element(document, 'p', 'font-body text-body-sm text-text-muted', line));
  if (item.topic) top.append(element(document, 'p', 'font-body text-body-sm text-text-muted', `Topic: ${item.topic}`));

  const bottom = element(document, 'div', 'flex flex-wrap items-center justify-between gap-gutter-sm pt-gutter-sm border-t border-outline-subtle');
  if (item.price) bottom.append(element(document, 'span', 'font-title text-title-md text-primary tabular-nums', item.price));
  bottom.append(...actions);
  article.append(top, bottom);
  return article;
}

/** FR-028, FR-029 */
function materialCard(document, material) {
  return card(document, material, {
    bySubject: MATERIALS_BY_SUBJECT,
    line: materialLine(material),
    actions: [button(document, 'View Material', address(MATERIAL_DETAILS, { id: material.id }))],
  });
}

/** FR-036, SRS 8.3: with a way to the guide that solves it (FR-039); when several do, the paper's page lists them. */
function paperCard(document, paper) {
  const actions = [button(document, 'View Paper', address(PAPER_DETAILS, { id: paper.id }))];
  if (paper.guides.length === 1) actions.push(button(document, 'Premium Guide', address(GUIDE_DETAILS, { id: paper.guides[0].id }), false));
  if (paper.guides.length > 1) actions.push(button(document, 'Premium Guides', address(PAPER_DETAILS, { id: paper.id }), false));
  return card(document, paper, { bySubject: PAPERS_BY_SUBJECT, line: paperLine(paper), actions });
}

/** FR-042: title, subject, class and price. */
function guideCard(document, guide) {
  return card(document, guide, {
    bySubject: GUIDES_BY_SUBJECT,
    line: '',
    actions: [button(document, 'View Guide', address(GUIDE_DETAILS, { id: guide.id }))],
  });
}

/** FR-021, FR-028: class, subject, topic, kind, access and keyword. */
export function bindMaterialsCatalogue(elements, { catalogue, document }) {
  return bindFilters(elements, { catalogue, document, listing: catalogue.materials, card: materialCard, none: 'No material matches these filters yet.' });
}

/** FR-030 to FR-033, FR-040, SRS 8.3: class, subject, topic, year, examination type and keyword. */
export function bindPapersLibrary(elements, { catalogue, document }) {
  return bindFilters(elements, { catalogue, document, listing: catalogue.papers, card: paperCard, none: 'No question paper matches these filters yet.' });
}

/** FR-041: class, subject and keyword. */
export function bindGuidesCatalogue(elements, { catalogue, document }) {
  return bindFilters(elements, { catalogue, document, listing: catalogue.guides, card: guideCard, none: 'No premium guide matches these filters yet.' });
}

/**
 * One subject's page: what it has for the class in the link or the student's own class (FR-005). The link gives
 * subjectId and, optionally, educationLevelId.
 */
async function bindBySubject(view, { catalogue, query, document }, { listing, card: cardOf, heading, noun, none, empty }) {
  const place = query.subjectId ? await found(() => catalogue.place(query)) : null;
  if (!place?.subject) return say(view, document, notAvailable('subject'));
  const { total } = await showPages(view.querySelector('[data-list=resources]'), document,
    page => listing({ educationLevelId: place.level?.id ?? '', subjectId: place.subject.id }, page), { card: cardOf, none: empty });

  const slot = slots(view, document, 'place');
  write(slot('crumb'), subjectIn(place));
  write(slot('title'), `${levelAndSubject(place)} ${heading}`);
  write(slot('summary'), counted(total, noun, none));
}

/** FR-021 */
export function bindMaterialsBySubject(view, context) {
  return bindBySubject(view, context, {
    listing: context.catalogue.materials, card: materialCard, heading: 'Academic Materials',
    noun: 'academic material', none: 'No academic materials yet', empty: 'No material in this subject yet.',
  });
}

/** FR-031, FR-032 */
export function bindPapersBySubject(view, context) {
  return bindBySubject(view, context, {
    listing: context.catalogue.papers, card: paperCard, heading: 'Question Papers',
    noun: 'question paper', none: 'No question papers yet', empty: 'No question paper in this subject yet.',
  });
}

/** FR-041 */
export function bindGuidesBySubject(view, context) {
  return bindBySubject(view, context, {
    listing: context.catalogue.guides, card: guideCard, heading: 'Premium Guides',
    noun: 'premium guide', none: 'No premium guides yet', empty: 'No premium guide in this subject yet.',
  });
}

/**
 * What every details page shows: title (also in the breadcrumb), subject, class and kind (leading to the subject's
 * page), access, a line of facts, topic, description and price. A missing or unknown resource says so.
 */
async function bindDetails(view, { id, document }, { load, what, bySubject, kind, facts, path }) {
  const item = id ? await found(load) : null;
  if (!item) {
    say(view, document, notAvailable(what));
    return null;
  }
  const slot = slots(view, document, 'resource');
  write(slot('crumb'), item.title);
  write(slot('title'), item.title);
  write(slot('meta'), [item.subject, item.level, kind(item)].filter(Boolean).join(' • '));
  link(slot('meta'), subjectAddress(bySubject, item));
  writeAccess(slot('access'), item.access);
  write(slot('facts'), facts(item));
  write(slot('topic'), item.topic ? `Topic: ${item.topic}` : '');
  if (slot('topic')) slot('topic').hidden = !item.topic;
  write(slot('description'), item.description ?? '');
  writePrice(slot('price'), item.price);
  offerPurchase(view, slot, path, item);
  const offer = (name, offered) => {
    const part = view.querySelector(`[data-part=${name}]`);
    if (part) part.hidden = !offered;
  };
  offer('download', item.downloadable); // FR-025, FR-035
  offer('preview', item.previewAvailable); // FR-043
  return item;
}

/** FR-022, FR-028, FR-029 */
export async function bindMaterialDetails(view, { catalogue, id, document }) {
  await bindDetails(view, { id, document }, {
    load: () => catalogue.material(id), what: 'material', bySubject: MATERIALS_BY_SUBJECT, path: 'materials',
    kind: material => material.materialType, facts: material => (material.updated ? `Updated ${material.updated}` : ''),
  });
}

/** FR-036; FR-039 and SRS 6.4: the guides that solve the paper are offered, never required. */
export async function bindPaperDetails(view, { catalogue, id, document }) {
  const paper = await bindDetails(view, { id, document }, {
    load: () => catalogue.paper(id), what: 'question paper', bySubject: PAPERS_BY_SUBJECT, path: 'question-papers',
    kind: item => item.examinationType, facts: item => [item.year && `Year ${item.year}`, item.source && `Source: ${item.source}`].filter(Boolean).join(' • '),
  });
  const part = view.querySelector('[data-part=guides]');
  if (!paper || !part || paper.guides.length === 0) return;
  view.querySelector('[data-list=guides]').replaceChildren(...paper.guides.map(guide =>
    button(document, `View Premium Guide: ${guide.title}`, address(GUIDE_DETAILS, { id: guide.id }), false)));
  part.hidden = false;
}

/** FR-042, SRS 8.4: with the paper it solves, when that paper is published. */
export async function bindGuideDetails(view, { catalogue, id, document }) {
  const guide = await bindDetails(view, { id, document }, {
    load: () => catalogue.guide(id), what: 'guide', bySubject: GUIDES_BY_SUBJECT, kind: () => '', facts: () => '', path: 'premium-guides',
  });
  const part = view.querySelector('[data-part=paper]');
  if (!guide || !part || !guide.questionPaperId) return;
  const paper = await found(() => catalogue.paper(guide.questionPaperId));
  if (!paper) return;
  const slot = slots(view, document, 'resource');
  write(slot('paper'), paper.title);
  link(slot('paper-link'), address(PAPER_DETAILS, { id: paper.id }));
  part.hidden = false;
}
