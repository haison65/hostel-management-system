const MAX_ROOMS = 100;

/**
 * The codes from P101 to P110 (FR-PROP-02), or only the first one if there is no last one. Null if
 * the two do not span a row of at most 100 rooms.
 */
export function roomCodes(first: string, last: string): string[] | null {
  if (!last) return [first];
  const start = split(first);
  const end = split(last);
  if (!start || !end || start.prefix !== end.prefix) return null;
  // P1 to P101 could be meant as P001 to P101, so nobody guesses
  if (start.digits.length !== end.digits.length) return null;
  const from = Number(start.digits);
  const count = Number(end.digits) - from + 1;
  if (count < 1 || count > MAX_ROOMS) return null;
  return Array.from(
    { length: count },
    (_, index) => start.prefix + String(from + index).padStart(start.digits.length, '0'),
  );
}

function split(code: string) {
  const [, prefix, digits] = /^(.*?)(\d{1,9})$/.exec(code) ?? [];
  return prefix === undefined || digits === undefined ? null : { prefix, digits };
}
