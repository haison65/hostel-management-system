import { z } from 'zod';

export const required = z.string().trim().min(1, 'Không được để trống');

export const email = required.pipe(z.email('Email không đúng định dạng'));

/** Spaces count, so nothing is trimmed (FR-AUTH-01). */
export const newPassword = z
  .string()
  .refine((value) => [...value].length >= 10, 'Mật khẩu cần ít nhất 10 ký tự');

export const newPasswordHint = 'Ít nhất 10 ký tự';
