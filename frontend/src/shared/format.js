// How every screen writes money, days and lesson lengths. Plain functions, so use cases may use them too.

/** 'UGX 15,000' */
export function money({ amount, currency }) {
  return `${currency} ${Number(amount).toLocaleString('en-US', { maximumFractionDigits: 2 })}`;
}

/** FR-029: '12 Nov 2026', the day in UTC, as the API's times are. */
export function day(instant) {
  return instant ? new Date(instant).toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric', timeZone: 'UTC' }) : '';
}

/** FR-012: a lesson's length in whole minutes, at least 1, so a short lesson never shows "0 min". */
export function minutes(seconds) {
  return seconds ? `${Math.max(1, Math.round(seconds / 60))} min` : '';
}
