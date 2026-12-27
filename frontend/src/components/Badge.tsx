import type { ComponentProps } from 'react';

const COLORS = {
  gray: 'bg-slate-200 text-slate-800',
  green: 'bg-green-100 text-green-900',
  blue: 'bg-sky-100 text-sky-900',
  amber: 'bg-amber-100 text-amber-900',
};

interface BadgeProps extends ComponentProps<'span'> {
  color?: keyof typeof COLORS;
}

/** A state in one or two words. */
export function Badge({ color = 'gray', ...span }: BadgeProps) {
  return (
    <span
      className={`shrink-0 self-start rounded-full px-3 py-1 text-sm font-medium ${COLORS[color]}`}
      {...span}
    />
  );
}
