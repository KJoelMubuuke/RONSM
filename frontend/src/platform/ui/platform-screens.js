// Screens: Audit Log, Reports & Analytics and Administrative Overview (SRS 4.3, 14.1).
// Tested in test/platform/platform-screens.test.js.
import { element, write } from '../../shared/ui/elements.js';
import { onSubmit } from '../../shared/ui/forms.js';

const CELL = 'p-gutter-md font-body text-body-md text-on-surface';

function row(document, cells) {
  const tr = element(document, 'tr', 'hover:bg-surface');
  tr.append(...cells.map(text => element(document, 'td', CELL, String(text))));
  return tr;
}

function nothing(document, columns, text) {
  const tr = element(document, 'tr', '');
  const td = element(document, 'td', 'p-gutter-md font-body text-body-md text-text-muted', text);
  td.setAttribute('colspan', String(columns));
  tr.append(td);
  return tr;
}

export async function bindAuditLog(view, { auditLog, document }) {
  const rows = view.querySelector('[data-list=audit]');
  const entries = await auditLog.entries();
  rows.replaceChildren(...(entries.length
    ? entries.map(entry => row(document, [entry.who, entry.action, entry.target, entry.when]))
    : [nothing(document, 4, 'Nothing has been recorded yet.')]));
}

export async function bindReports(view, { reports, document }) {
  const form = view.querySelector('[data-form=period]');
  const slot = name => view.querySelector(`[data-report=${name}]`);

  function show(report) {
    form.querySelector('[name=from]').value = report.from;
    form.querySelector('[name=to]').value = report.to;
    write(slot('purchases'), String(report.purchases));
    write(slot('revenue'), report.totals.join(' · '));
    view.querySelector('[data-list=sales]').replaceChildren(...(report.lines.length
      ? report.lines.map(line => row(document, [line.title, line.purchases, line.revenue]))
      : [nothing(document, 3, 'No sales in this period.')]));
  }

  onSubmit(form, async ({ from, to }) => show(await reports.sales({ from, to })), document);
  show(await reports.sales());
}

export async function bindOverview(view, { overview, document }) {
  const summary = await overview.summary();
  const slot = name => view.querySelector(`[data-overview=${name}]`);
  write(slot('students'), String(summary.students));
  write(slot('awaiting-count'), String(summary.awaiting.length));
  write(slot('purchases'), String(summary.purchases));
  write(slot('revenue'), summary.revenue.join(' · '));
  view.querySelector('[data-list=awaiting]').replaceChildren(...(summary.awaiting.length
    ? summary.awaiting.slice(0, 5).map(title => element(document, 'p', 'p-gutter-sm rounded border border-outline-subtle font-title text-title-sm text-on-surface', title))
    : [element(document, 'p', 'font-body text-body-md text-text-muted', 'Nothing is waiting for review.')]));
}

/**
 * A-42: each switch an administrator may change is saved as soon as it is flipped; fixed rules are shown, not offered.
 * A-52: the lesson pass prices, in Uganda shillings; a purchase already started keeps the price it recorded.
 */
export async function bindSettings(view, { settings, passes, document }) {
  const prices = view.querySelector('form[data-form=lesson-pass-prices]');
  if (prices && passes) await bindLessonPassPrices(prices, { passes, document });
  const current = await settings.load();
  const status = view.querySelector('[data-settings=status]');
  const papers = view.querySelector('[name=questionPapersFree]');
  if (papers) {
    papers.checked = current.questionPapersFree;
    papers.disabled = true;
  }
  const review = view.querySelector('[name=premiumGuideReviewRequired]');
  review.checked = current.premiumGuideReviewRequired;
  review.addEventListener('change', async () => {
    write(status, 'Saving…');
    try {
      await settings.change({ premiumGuideReviewRequired: review.checked });
      write(status, 'Saved.');
    } catch (error) {
      review.checked = !review.checked;
      write(status, error.message);
    }
  });
}

async function bindLessonPassPrices(form, { passes, document }) {
  const status = form.querySelector('[data-passes=status]');
  const saved = new Map();
  for (const { plan, price } of (await passes.load()).offers) {
    const input = form.querySelector(`[name=${plan}]`);
    if (!input) continue;
    input.value = String(price.amount);
    saved.set(plan, input.value);
  }
  onSubmit(form, async fields => {
    write(status, 'Saving…');
    try {
      for (const [plan, before] of saved) {
        const amount = String(fields[plan] ?? '').trim();
        if (amount === before) continue;
        await passes.change(plan, { amount: Number(amount), currency: 'UGX' });
        saved.set(plan, amount);
      }
    } catch (error) {
      write(status, '');
      throw error;
    }
    write(status, 'Saved. New purchases pay the new prices.');
  }, document);
}
