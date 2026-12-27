import { expect, test } from 'vitest';
import { roomCodes } from './roomCodes';

test('FRPROP02_P101 to P110 are ten rooms', () => {
  const codes = roomCodes('P101', 'P110');

  expect(codes).toHaveLength(10);
  expect(codes?.[0]).toBe('P101');
  expect(codes?.[9]).toBe('P110');
});

test('FRPROP02_an empty end means one room, whatever its code', () => {
  expect(roomCodes('Gác mái', '')).toEqual(['Gác mái']);
});

test('FRPROP02_leading zeros stay', () => {
  expect(roomCodes('A08', 'A11')).toEqual(['A08', 'A09', 'A10', 'A11']);
});

test.each([
  ['P110', 'P101'],
  ['P101', 'Q110'],
  ['P101', 'P'],
  ['P1', 'P101'],
])('FRPROP02_%s to %s is not a row of at most 100 rooms', (first, last) => {
  expect(roomCodes(first, last)).toBeNull();
});
