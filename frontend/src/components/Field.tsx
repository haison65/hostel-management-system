import { useId, type ComponentProps } from 'react';

interface FieldProps extends ComponentProps<'input'> {
  label: string;
  hint?: string;
  error?: string;
}

/** An input with its label. Screen readers read the hint or the error together with it. */
export function Field({ label, hint, error, ...input }: FieldProps) {
  const id = useId();
  const message = error ?? hint;
  return (
    <div>
      <label htmlFor={id} className="block font-medium">
        {label}
      </label>
      <input
        id={id}
        aria-invalid={error !== undefined}
        aria-describedby={message ? `${id}-message` : undefined}
        className="mt-1 block min-h-12 w-full rounded-lg border border-slate-500 bg-white px-3 text-base focus-visible:outline-2 focus-visible:outline-teal-700 aria-invalid:border-red-700"
        {...input}
      />
      {message && (
        <p
          id={`${id}-message`}
          className={`mt-1 text-sm ${error ? 'text-red-700' : 'text-slate-600'}`}
        >
          {message}
        </p>
      )}
    </div>
  );
}
