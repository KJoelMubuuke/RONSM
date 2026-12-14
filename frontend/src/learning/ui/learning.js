// Composition root of the learning screens: it builds the use cases on the browser's HTTP client and binds whichever
// learning view the screen has. accounts/ui/accounts.js, loaded by the same screens, keeps visitors out and fills the
// top bar. The binders are tested in test/learning/; this file only joins them to the browser.
import { http } from '../../shared/ui/browser.js';
import { showMessage } from '../../shared/ui/forms.js';
import { createLearningApi } from '../infrastructure/learning-api.js';
import { createLibrary } from '../application/library.js';
import { createProgress } from '../application/progress.js';
import { bindFavouriteLessons, bindMyLibrary } from './library-screens.js';
import { bindLearningProgress } from './progress-screens.js';

const api = createLearningApi(http);
const library = createLibrary({ api });
const progress = createProgress({ api });
const find = selector => document.querySelector(selector);

async function start() {
  const favourites = find('[data-view=favourites]');
  if (favourites) await bindFavouriteLessons(favourites, { library, document });
  const shelves = find('[data-view=library]');
  if (shelves) await bindMyLibrary(shelves, { library, document });
  const history = find('[data-view=progress]');
  if (history) await bindLearningProgress(history, { progress, document });
}

start().catch(error => {
  if (error.status === 401) return; // accounts.js sends the visitor to sign in
  showMessage(find('main') ?? document.body, error.message, document);
});
