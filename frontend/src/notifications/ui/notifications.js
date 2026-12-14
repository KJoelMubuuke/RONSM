// Composition root of the Notifications screen: it builds the use case on the browser's HTTP client and binds the
// view. accounts/ui/accounts.js, loaded by the same screen, keeps visitors out and fills the top bar.
import { http } from '../../shared/ui/browser.js';
import { showMessage } from '../../shared/ui/forms.js';
import { createNotificationsApi } from '../infrastructure/notifications-api.js';
import { createNotifications } from '../application/notifications.js';
import { bindNotifications } from './notification-screens.js';

const notifications = createNotifications({ api: createNotificationsApi(http) });
const view = document.querySelector('[data-view=notifications]');

if (view) {
  bindNotifications(view, { notifications, document }).catch(error => {
    if (error.status === 401) return; // accounts.js sends the visitor to sign in
    showMessage(document.querySelector('main') ?? document.body, error.message, document);
  });
}
