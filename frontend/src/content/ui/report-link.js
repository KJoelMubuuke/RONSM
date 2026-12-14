// Screen binder: the Report an Error link of a premium guide's page (FR-052). Support's help form, opened from here,
// offers the guide error report and sends it with this guide. Tested in test/content/report-link.test.js.
import { address } from '../../shared/ui/elements.js';

const HELP = '/support/pages/help-support/HelpAndSupport.html';

export function bindReportLink(view, { id }) {
  const link = view.querySelector('[data-link=report-error]');
  if (!link) return;
  if (!id) {
    link.hidden = true;
    return;
  }
  link.setAttribute('href', address(HELP, { guideId: id }));
}
