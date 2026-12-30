// Composition root of the administrator's platform screens: it builds the use cases on the browser's HTTP client and
// binds whichever view the page has. accounts/ui/accounts.js, loaded by the same pages, keeps out everyone but staff.
import { http } from '../../shared/ui/browser.js';
import { showMessage } from '../../shared/ui/forms.js';
import { createPlatformApi } from '../infrastructure/platform-api.js';
import { createAuditLog } from '../application/audit-log.js';
import { createReports, createOverview } from '../application/reports.js';
import { bindAuditLog, bindReports, bindOverview, bindSettings } from './platform-screens.js';

const api = createPlatformApi(http);
const screens = {
  'audit-log': view => bindAuditLog(view, { auditLog: createAuditLog({ api }), document }),
  reports: view => bindReports(view, { reports: createReports({ api }), document }),
  overview: view => bindOverview(view, { overview: createOverview({ api }), document }),
  settings: view => bindSettings(view, {
    settings: { load: api.settings, change: api.changeSettings },
    passes: { load: api.lessonPasses, change: api.changeLessonPassPrice },
    document,
  }),
};

for (const [name, bind] of Object.entries(screens)) {
  const view = document.querySelector(`[data-view=${name}]`);
  if (view) {
    bind(view).catch(error => {
      if (error.status === 401 || error.status === 403) return; // accounts.js sends the visitor away
      showMessage(view, error.message, document);
    });
  }
}
