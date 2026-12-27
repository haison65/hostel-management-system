import { afterEach, expect, test, vi } from 'vitest';
import { formatDate, formatMoney, formatNumber, formatTime, parseNumber, today } from './format';

afterEach(() => {
  vi.useRealTimers();
});

test('money, numbers and dates look as in SRS 9.1', () => {
  expect(formatMoney(1131200)).toBe('1.131.200\u00a0₫');
  expect(formatNumber(2400.55)).toBe('2.400,55');
  expect(formatDate('2027-04-03')).toBe('03/04/2027');
});

test('a moment is shown in Vietnamese time, wherever the browser is', () => {
  expect(formatTime('2027-04-02T17:30:00Z')).toBe('00:30 03/04/2027');
});

test('today is the day in Vietnam', () => {
  vi.useFakeTimers({ now: new Date('2027-03-31T17:30:00Z') });

  expect(today()).toBe('2027-04-01');
});

test.each([
  ['2500000', 2500000],
  ['2.500.000', 2500000],
  [' 2.400 ', 2400],
  ['2400,55', 2400.55],
  ['1.901,5', 1901.5],
  ['0', 0],
])('BR04_%s is read as %d', (text, number) => {
  expect(parseNumber(text)).toBe(number);
});

// 2.40 could be two dong forty or a slip for 2.400, so nobody guesses
test.each(['', 'abc', '2.40', '2400.55', '25.00.000', '2,555', '-1', '1e6'])(
  'BR04_%j is not a number',
  (text) => {
    expect(parseNumber(text)).toBeNull();
  },
);
