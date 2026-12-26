import type { ComponentProps } from 'react';

const STYLES = {
  primary: 'bg-teal-700 text-white hover:bg-teal-800',
  secondary: 'border border-slate-400 bg-white text-slate-900 hover:bg-slate-100',
};

interface ButtonProps extends ComponentProps<'button'> {
  variant?: keyof typeof STYLES;
}

export function Button({ variant = 'primary', ...button }: ButtonProps) {
  return (
    <button
      type="button"
      className={`min-h-12 w-full rounded-lg px-4 py-2 font-medium focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-teal-700 disabled:opacity-60 ${STYLES[variant]}`}
      {...button}
    />
  );
}
