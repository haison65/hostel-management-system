import type { ReactNode } from 'react';

/** Buttons next to each other, as wide as their text. */
export function Actions({ children }: { children: ReactNode }) {
  return <div className="flex flex-wrap gap-2 *:w-auto">{children}</div>;
}
