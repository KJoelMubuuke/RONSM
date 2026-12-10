// Composition root of the curriculum screens: it builds the use cases on the browser's HTTP client and binds
// whichever curriculum lists the screen has. accounts/ui/accounts.js, loaded by the same screens, keeps visitors
// out and fills the top bar. The binders are tested in test/curriculum/screens.test.js; this file only joins them to
// the browser.
import { http } from '../../shared/ui/browser.js';
import { showMessage } from '../../shared/ui/forms.js';
import { createCurriculumApi } from '../infrastructure/curriculum-api.js';
import { createCurriculumAdmin } from '../application/curriculum-admin.js';
import { bindSubjects, bindTopics } from './curriculum-screens.js';

const curriculum = createCurriculumAdmin({ api: createCurriculumApi(http) });
const find = selector => document.querySelector(selector);
const dialogs = { prompt: (text, value) => window.prompt(text, value), alert: text => window.alert(text) };

async function start() {
  const subjects = find('[data-list=subjects]');
  if (subjects) await bindSubjects({ list: subjects, form: find('form[data-form=add-subject]') }, { curriculum, ...dialogs, document });
  const topics = find('[data-list=topics]');
  if (topics) await bindTopics({ list: topics, form: find('form[data-form=add-topic]') }, { curriculum, ...dialogs, document });
}

start().catch(error => {
  if (error.status === 401) return; // accounts.js sends the visitor to sign in
  showMessage(find('main') ?? document.body, error.message, document);
});
