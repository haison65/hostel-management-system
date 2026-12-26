import type { ReactNode } from 'react';

/** A page with a single task, such as logging in. */
export function Page({ title, children }: { title: string; children: ReactNode }) {
  return (
    <main className="mx-auto flex max-w-md flex-col gap-4 px-4 py-8">
      <title>{`${title} | QLPT`}</title>
      <h1 className="text-2xl font-semibold">{title}</h1>
      {children}
    </main>
  );
}
