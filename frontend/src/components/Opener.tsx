import { useState, type ReactNode } from 'react';
import { Button } from './Button';
import { Actions } from './Actions';

interface OpenerProps {
  label: string;
  /** The full name for screen readers, where the same label stands next to many entries. */
  name?: string;
  variant?: 'primary' | 'secondary';
  children: (close: () => void) => ReactNode;
}

/** A button that is replaced by a form. The form gets the function that closes it again. */
export function Opener({ label, name, variant = 'secondary', children }: OpenerProps) {
  const [open, setOpen] = useState(false);
  if (!open) {
    return (
      <Button variant={variant} aria-label={name} onClick={() => setOpen(true)}>
        {label}
      </Button>
    );
  }
  const close = () => setOpen(false);
  return (
    <div
      ref={focusFirstField}
      tabIndex={-1}
      className="flex basis-full flex-col gap-4 rounded-lg border border-slate-300 bg-slate-50 p-4"
    >
      {children(close)}
      <Actions>
        <Button variant="secondary" onClick={close}>
          Đóng
        </Button>
      </Actions>
    </div>
  );
}

// The button that had the focus is gone. A confirmation gets the focus itself, not its button, so
// that pressing Enter twice does not skip the question.
function focusFirstField(box: HTMLElement | null) {
  (box?.querySelector<HTMLElement>('input, select') ?? box)?.focus();
}
