import { test } from 'node:test';
import assert from 'node:assert/strict';
import { day, minutes, money } from '../../src/shared/format.js';

test('money is written with its currency and thousands separated', () => {
  assert.equal(money({ amount: 15000, currency: 'UGX' }), 'UGX 15,000');
  assert.equal(money({ amount: '2500.5', currency: 'USD' }), 'USD 2,500.5');
});

test('a day is written in UTC, as the API gives times', () => {
  assert.equal(day('2026-12-14T23:30:00Z'), '14 Dec 2026');
  assert.equal(day(null), '');
});

test('a lesson\'s length is in whole minutes, never 0, and empty when unknown', () => {
  assert.equal(minutes(2520), '42 min');
  assert.equal(minutes(20), '1 min');
  assert.equal(minutes(null), '');
});
