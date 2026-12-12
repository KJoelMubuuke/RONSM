// Composition root of the content screens: it builds the use cases on the browser's HTTP client and binds whichever
// content views the screen has. accounts/ui/accounts.js, loaded by the same screens, keeps visitors out and fills
// the top bar. The binders are tested in test/content/lesson-screens.test.js and document-screens.test.js; this
// file only joins them to the browser.
import { http } from '../../shared/ui/browser.js';
import { showMessage } from '../../shared/ui/forms.js';
import { createContentApi } from '../infrastructure/content-api.js';
import { createCatalogue } from '../application/catalogue.js';
import { bindLessonsCatalogue, bindLessonDetails, bindSubjectLessons, bindTopicLessons } from './lesson-screens.js';

const catalogue = createCatalogue({ api: createContentApi(http) });
const find = selector => document.querySelector(selector);
const query = Object.fromEntries(new URLSearchParams(window.location.search));

async function start() {
  const filters = find('form[data-form=lesson-filters]');
  if (filters) await bindLessonsCatalogue({ filters, list: find('[data-list=lessons]') }, { catalogue, document });
  const subject = find('[data-view=subject]');
  if (subject) await bindSubjectLessons(subject, { catalogue, query, document });
  const topic = find('[data-view=topic]');
  if (topic) await bindTopicLessons(topic, { catalogue, query, document });
  const lesson = find('[data-view=lesson]');
  if (lesson) await bindLessonDetails(lesson, { catalogue, id: query.id, document });
}

start().catch(error => {
  if (error.status === 401) return; // accounts.js sends the visitor to sign in
  showMessage(find('main') ?? document.body, error.message, document);
});
