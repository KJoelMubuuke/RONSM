// Composition root of the learning screens: it builds the use cases on the browser's HTTP client and binds whichever
// learning view the screen has. accounts/ui/accounts.js, loaded by the same screens, keeps visitors out and fills the
// top bar. The binders are tested in test/learning/; this file only joins them to the browser.
import { http, navigate } from '../../shared/ui/browser.js';
import { showMessage } from '../../shared/ui/forms.js';
import { createLearningApi } from '../infrastructure/learning-api.js';
import { createFileFetcher, createOfflineStore } from '../infrastructure/offline-store.js';
import { createLibrary } from '../application/library.js';
import { createProgress } from '../application/progress.js';
import { createPlayer } from '../application/player.js';
import { createHome } from '../application/home.js';
import { createDownloads } from '../application/downloads.js';
import { bindFavouriteLessons, bindMyLibrary } from './library-screens.js';
import { bindLearningProgress } from './progress-screens.js';
import { bindVideoLessonPlayer } from './player-screens.js';
import { bindStudentDashboard } from './home-screens.js';
import { bindDownloadDetails, bindMyDownloads } from './download-screens.js';

const api = createLearningApi(http);
const library = createLibrary({ api });
const progress = createProgress({ api });
const player = createPlayer({ api });
const home = createHome({ api });
// SRS 7.6, 13, A-39: copies kept in this browser; the files come straight from storage through signed links.
const downloads = createDownloads({
  api, store: createOfflineStore(window.indexedDB), fetchFile: createFileFetcher((...args) => window.fetch(...args)),
});
const find = selector => document.querySelector(selector);
const query = Object.fromEntries(new URLSearchParams(window.location.search));

async function start() {
  const dashboard = find('[data-view=home]');
  if (dashboard) await bindStudentDashboard(dashboard, { home, document });
  const favourites = find('[data-view=favourites]');
  if (favourites) await bindFavouriteLessons(favourites, { library, document });
  const shelves = find('[data-view=library]');
  if (shelves) await bindMyLibrary(shelves, { library, document });
  const history = find('[data-view=progress]');
  if (history) await bindLearningProgress(history, { progress, document });
  const watching = find('[data-view=player]');
  if (watching) {
    // FR-014: the place is kept when the student leaves the page, too.
    const leaving = keep => window.addEventListener('pagehide', keep);
    await bindVideoLessonPlayer(watching, { player, id: query.id, document, leaving });
  }
  const kept = find('[data-view=downloads]');
  if (kept) await bindMyDownloads(kept, { downloads, document });
  const copy = find('[data-view=download]');
  if (copy) {
    await bindDownloadDetails(copy, {
      downloads, kind: query.kind, id: query.id, document, navigate, toUrl: file => URL.createObjectURL(file),
    });
  }
}

// SRS 13, A-39: the pages opened here are kept, so My Downloads and its copies open without a connection.
navigator.serviceWorker?.register('/service-worker.js').catch(() => {});

start().catch(error => {
  if (error.status === 401) return; // accounts.js sends the visitor to sign in
  showMessage(find('main') ?? document.body, error.message, document);
});
