// Composition root of the content screens: it builds the use cases on the browser's HTTP client and binds whichever
// content views the screen has. accounts/ui/accounts.js, loaded by the same screens, keeps visitors out and fills
// the top bar. The binders are tested in test/content/lesson-screens.test.js and document-screens.test.js; this
// file only joins them to the browser.
import { http } from '../../shared/ui/browser.js';
import { showMessage } from '../../shared/ui/forms.js';
import { createContentApi } from '../infrastructure/content-api.js';
import { createCatalogue } from '../application/catalogue.js';
import { bindLessonsCatalogue, bindLessonDetails, bindSubjectLessons, bindTopicLessons } from './lesson-screens.js';
import {
  bindMaterialsCatalogue, bindPapersLibrary, bindGuidesCatalogue,
  bindMaterialsBySubject, bindPapersBySubject, bindGuidesBySubject,
  bindMaterialDetails, bindPaperDetails, bindGuideDetails,
} from './document-screens.js';

const catalogue = createCatalogue({ api: createContentApi(http) });
const find = selector => document.querySelector(selector);
const query = Object.fromEntries(new URLSearchParams(window.location.search));

/** Catalogues: the filter form and the list it fills. */
const catalogues = [
  ['lesson-filters', 'lessons', bindLessonsCatalogue],
  ['material-filters', 'materials', bindMaterialsCatalogue],
  ['paper-filters', 'papers', bindPapersLibrary],
  ['guide-filters', 'guides', bindGuidesCatalogue],
];
/** Pages about one subject or topic: the link gives the subject (and topic), and optionally the class. */
const places = [
  ['subject', bindSubjectLessons], ['topic', bindTopicLessons],
  ['materials-subject', bindMaterialsBySubject], ['papers-subject', bindPapersBySubject], ['guides-subject', bindGuidesBySubject],
];
/** Details pages: the link gives the id. */
const details = [['lesson', bindLessonDetails], ['material', bindMaterialDetails], ['paper', bindPaperDetails], ['guide', bindGuideDetails]];

async function start() {
  for (const [form, list, bind] of catalogues) {
    const filters = find(`form[data-form=${form}]`);
    if (filters) await bind({ filters, list: find(`[data-list=${list}]`) }, { catalogue, document });
  }
  for (const [name, bind] of places) {
    const view = find(`[data-view=${name}]`);
    if (view) await bind(view, { catalogue, query, document });
  }
  for (const [name, bind] of details) {
    const view = find(`[data-view=${name}]`);
    if (view) await bind(view, { catalogue, id: query.id, document });
  }
}

start().catch(error => {
  if (error.status === 401) return; // accounts.js sends the visitor to sign in
  showMessage(find('main') ?? document.body, error.message, document);
});
