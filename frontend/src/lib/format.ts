const ZONE = 'Asia/Ho_Chi_Minh';

const number = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 2 });
const day = new Intl.DateTimeFormat('sv-SE', { timeZone: ZONE });
const clock = new Intl.DateTimeFormat('sv-SE', { timeZone: ZONE, timeStyle: 'short' });

export const formatNumber = (value: number) => number.format(value);

/** 1.131.200 ₫ */
export const formatMoney = (dong: number) => `${formatNumber(dong)}\u00a0₫`;

/** 2027-04-03 as 03/04/2027 */
export const formatDate = (date: string) => date.split('-').reverse().join('/');

/** A moment as the clock in Vietnam shows it, wherever the browser is. */
export function formatTime(moment: string) {
  const date = new Date(moment);
  return `${clock.format(date)} ${formatDate(day.format(date))}`;
}

/** Today in Vietnam, as 2027-04-03. */
export const today = () => day.format(new Date());

/**
 * Reads a number as Vietnamese write it: 2.400,55. A dot is accepted only between groups of three
 * digits, so 2.40 is refused instead of becoming 240 or 2,4.
 */
export function parseNumber(text: string): number | null {
  const trimmed = text.trim();
  if (!/^(\d+|\d{1,3}(\.\d{3})+)(,\d{1,2})?$/.test(trimmed)) return null;
  const value = Number(trimmed.replaceAll('.', '').replace(',', '.'));
  return value <= Number.MAX_SAFE_INTEGER ? value : null;
}
