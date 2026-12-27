import { z } from 'zod';
import { formatNumber, parseNumber } from './format';

/** Fields of forms. Each takes the text in the input and gives what the API expects. */

export const required = z.string().trim().min(1, 'Không được để trống');

export const email = required.pipe(z.email('Email không đúng định dạng'));

/** Null if left empty. */
export const optional = z
  .string()
  .trim()
  .transform((text) => text || null);

export const date = z.string().min(1, 'Chọn một ngày');

const number = (message: string, allowed: (value: number) => boolean) =>
  z.string().transform((text, context) => {
    const value = parseNumber(text);
    if (value !== null && allowed(value)) return value;
    context.addIssue({ code: 'custom', message });
    return z.NEVER;
  });

export const wholeNumber = (min: number, max: number) =>
  number(
    `Nhập số từ ${min} đến ${max}`,
    (value) => Number.isInteger(value) && value >= min && value <= max,
  );

/** Money is whole dong. */
export const dong = number('Nhập số tiền, ví dụ 2.500.000', Number.isInteger);

const MAX_PRICE = 9_999_999_999;

/** A price per unit may have two decimals (BR-04). */
export const unitPrice = number(
  'Nhập đơn giá, ví dụ 2.400 hoặc 2.400,5',
  (value) => value <= MAX_PRICE,
);

/** What the input shows for a stored number. */
export const asText = (value: number | null) => (value === null ? '' : formatNumber(value));
