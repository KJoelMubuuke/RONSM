// Composition root of the support screens: it builds the support use case on the browser's HTTP client and binds the
// screen's view. accounts/ui/accounts.js, loaded by the same screens, keeps visitors out and fills the top bar.
import { http } from '../../shared/ui/browser.js';
import { showMessage } from '../../shared/ui/forms.js';
import { createSupportApi } from '../infrastructure/support-api.js';
import { createSupport } from '../application/support.js';
import { bindHelpAndSupport, bindSupportQueue } from './support-screens.js';

const support = createSupport({ api: createSupportApi(http) });
const find = selector => document.querySelector(selector);
const query = new URLSearchParams(window.location.search);

async function start() {
  const help = find('[data-view=help]');
  if (help) await bindHelpAndSupport(help, { support, guideId: query.get('guideId'), document });
  const queue = find('[data-view=support-queue]');
  if (queue) await bindSupportQueue(queue, { support, kind: queue.dataset.queue, document });
}

start().catch(error => {
  if (error.status === 401) return; // accounts.js sends the visitor to sign in
  showMessage(find('main') ?? document.body, error.message, document);
});
