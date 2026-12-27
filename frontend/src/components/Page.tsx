import type { ReactNode } from 'react';

interface PageProps {
  title: string;
  /** For lists and pages with several parts. The narrow page has a single task, such as logging in. */
  wide?: boolean;
  children: ReactNode;
}

export function Page({ title, wide = false, children }: PageProps) {
  return (
    <main
      className={`mx-auto flex flex-col gap-4 px-4 ${wide ? 'max-w-5xl py-6' : 'max-w-md py-8'}`}
    >
      <title>{`${title} | QLPT`}</title>
      <h1 className="text-2xl font-semibold wrap-anywhere">{title}</h1>
      {children}
    </main>
  );
}
