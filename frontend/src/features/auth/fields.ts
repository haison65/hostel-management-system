import { z } from 'zod';

/** Spaces count, so nothing is trimmed (FR-AUTH-01). */
export const newPassword = z
  .string()
  .refine((value) => [...value].length >= 10, 'Mật khẩu cần ít nhất 10 ký tự');

export const newPasswordHint = 'Ít nhất 10 ký tự';
