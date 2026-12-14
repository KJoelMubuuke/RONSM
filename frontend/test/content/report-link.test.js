import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bindReportLink } from '../../src/content/ui/report-link.js';
import { el } from '../dom.js';

test('FR-052: a guide\'s page links to the help form, opened to report an error in this guide', () => {
  const report = el('a', { 'data-link': 'report-error', href: '#' });
  const view = el('main', {}, report);

  bindReportLink(view, { id: 'gui-1' });

  assert.equal(report.getAttribute('href'), '/support/pages/help-support/HelpAndSupport.html?guideId=gui-1');
});

test('without a guide id the link is hidden', () => {
  const report = el('a', { 'data-link': 'report-error' });

  bindReportLink(el('main', {}, report), { id: undefined });

  assert.equal(report.hidden, true);
});
