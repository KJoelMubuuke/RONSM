// Use cases: sales reports (SRS 4.3, 14.1) and the administrator's overview (SRS 14.1). Days are UTC days, as the
// API's are (A-41); a period is the last 30 days, today included, unless the administrator picks another.
import { money } from '../../shared/format.js';

const today = () => new Date().toISOString().slice(0, 10);

function lastThirtyDays(day) {
  const start = new Date(`${day}T00:00:00Z`);
  start.setUTCDate(start.getUTCDate() - 29);
  return { from: start.toISOString().slice(0, 10), to: day };
}

function described(report) {
  return {
    from: report.from,
    to: report.to,
    purchases: report.lines.reduce((sum, line) => sum + line.purchases, 0),
    totals: report.totals.length ? report.totals.map(money) : ['None yet'],
    lines: report.lines.map(line => ({ title: line.title ?? line.resource, purchases: line.purchases, revenue: money(line.revenue) })),
  };
}

export function createReports({ api, today: now = today }) {
  return {
    async sales({ from, to } = {}) {
      const period = from && to ? { from, to } : lastThirtyDays(now());
      return described(await api.salesReport(period.from, period.to));
    },
  };
}

export function createOverview({ api, today: now = today }) {
  return {
    async summary() {
      const period = lastThirtyDays(now());
      const [users, waiting, report] = await Promise.all([api.users(), api.reviewQueue(), api.salesReport(period.from, period.to)]);
      const sales = described(report);
      return {
        students: users.filter(user => user.role === 'STUDENT').length,
        awaiting: waiting.map(item => item.title),
        purchases: sales.purchases,
        revenue: sales.totals,
      };
    },
  };
}
