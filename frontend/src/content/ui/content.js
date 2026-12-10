// Composition root of the content screens: it builds the use cases on the browser's HTTP client and binds whichever
// content views the screen has. accounts/ui/accounts.js, loaded by the same screens, keeps visitors out and fills
// the top bar. The binders are tested in test/content/screens.test.js; this file only joins them to the browser.
import { http } from '../../shared/ui/browser.js';
import { showMessage } from '../../shared/ui/forms.js';
import { createContentApi } from '../infrastructure/content-api.js';
import { createCatalogue } from '../application/catalogue.js';
import { bindLessonsCatalogue, bindLessonDetails } from './content-screens.js';

const catalogue = createCatalogue({ api: createContentApi(http) });
const find = selector => document.querySelector(selector);

async function start() {
  const lessons = find('[data-list=lessons]');
  if (lessons) await bindLessonsCatalogue({ filters: find('form[data-form=lesson-filters]'), list: lessons }, { catalogue, document });
  const lesson = find('[data-view=lesson]');
  if (lesson) await bindLessonDetails(lesson, { catalogue, id: new URLSearchParams(window.location.search).get('id'), document });
}

start().catch(error => {
  if (error.status === 401) return; // accounts.js sends the visitor to sign in
  showMessage(find('main') ?? document.body, error.message, document);
});
