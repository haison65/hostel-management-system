import { useMutation } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import { Button } from './Button';
import { ErrorNotice } from './ErrorNotice';
import { Opener } from './Opener';

interface ConfirmButtonProps {
  label: string;
  name?: string;
  /** What the button of the second step says. */
  confirm: string;
  action: () => Promise<unknown>;
  /** What will happen. */
  children: ReactNode;
}

/** An action with consequences: the first click explains them, the second one acts. */
export function ConfirmButton({ label, name, confirm, action, children }: ConfirmButtonProps) {
  return (
    <Opener label={label} name={name}>
      {(close) => (
        <Question confirm={confirm} action={action} onDone={close}>
          {children}
        </Question>
      )}
    </Opener>
  );
}

interface QuestionProps extends Pick<ConfirmButtonProps, 'confirm' | 'action' | 'children'> {
  onDone: () => void;
}

function Question({ confirm, action, onDone, children }: QuestionProps) {
  const mutation = useMutation({ mutationFn: action, onSuccess: onDone });
  return (
    <>
      <p>{children}</p>
      <ErrorNotice error={mutation.error} />
      <Button disabled={mutation.isPending} onClick={() => mutation.mutate()}>
        {confirm}
      </Button>
    </>
  );
}
