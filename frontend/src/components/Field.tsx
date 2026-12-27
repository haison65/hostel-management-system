import { useId, type ComponentProps, type ReactNode } from 'react';

interface Labelled {
  label: string;
  hint?: string;
  error?: string;
}

const CONTROL =
  'mt-1 block min-h-12 w-full rounded-lg border border-slate-500 bg-white px-3 text-base focus-visible:outline-2 focus-visible:outline-teal-700 aria-invalid:border-red-700';

/** An input with its label. Screen readers read the hint or the error together with it. */
export function Field({ label, hint, error, ...input }: Labelled & ComponentProps<'input'>) {
  const id = useId();
  return (
    <div>
      <Label id={id}>{label}</Label>
      <input className={CONTROL} {...describe(id, hint, error)} {...input} />
      <Message id={id} hint={hint} error={error} />
    </div>
  );
}

export function SelectField({
  label,
  hint,
  error,
  ...select
}: Labelled & ComponentProps<'select'>) {
  const id = useId();
  return (
    <div>
      <Label id={id}>{label}</Label>
      <select className={CONTROL} {...describe(id, hint, error)} {...select} />
      <Message id={id} hint={hint} error={error} />
    </div>
  );
}

export function CheckField({ label, hint, error, ...input }: Labelled & ComponentProps<'input'>) {
  const id = useId();
  return (
    <div>
      <div className="flex min-h-12 items-center gap-3">
        <input
          type="checkbox"
          className="size-5 shrink-0 accent-teal-700"
          {...describe(id, hint, error)}
          {...input}
        />
        <Label id={id}>{label}</Label>
      </div>
      <Message id={id} hint={hint} error={error} />
    </div>
  );
}

const describe = (id: string, hint?: string, error?: string) => ({
  id,
  'aria-invalid': error !== undefined,
  'aria-describedby': (error ?? hint) ? `${id}-message` : undefined,
});

function Label({ id, children }: { id: string; children: ReactNode }) {
  return (
    <label htmlFor={id} className="block font-medium">
      {children}
    </label>
  );
}

function Message({ id, hint, error }: { id: string; hint?: string; error?: string }) {
  const message = error ?? hint;
  if (!message) return null;
  return (
    <p id={`${id}-message`} className={`mt-1 text-sm ${error ? 'text-red-700' : 'text-slate-600'}`}>
      {message}
    </p>
  );
}
