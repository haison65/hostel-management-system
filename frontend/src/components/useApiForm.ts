import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import {
  get,
  useForm,
  type DefaultValues,
  type FieldError,
  type FieldErrors,
  type FieldValues,
  type Path,
  type UseFormReturn,
} from 'react-hook-form';
import type { z } from 'zod';
import { ApiError } from '../lib/api';

export const errorOf = (errors: FieldErrors, name: string) =>
  (get(errors, name) as FieldError | undefined)?.message;

/** Props for the Field with this name. */
export const inputProps = <Input extends FieldValues>(
  { register, formState }: Pick<UseFormReturn<Input>, 'register' | 'formState'>,
  name: Path<Input>,
) => ({ ...register(name), error: errorOf(formState.errors, name) });

interface Options<Input extends FieldValues, Output> {
  /** Checks what is in the inputs and turns it into what `submit` needs. */
  schema: z.ZodType<Output, Input>;
  defaultValues: DefaultValues<NoInfer<Input>>;
  submit: (values: Output) => Promise<unknown>;
  /** The input for a field of the API, where the names differ. */
  inputOf?: (apiField: string) => string;
  /** Values to set after saving, for a form that stays open. */
  afterSave?: Partial<NoInfer<Input>>;
}

/**
 * A form that is checked in the browser and then sent to the API. Errors the server reports for a
 * field appear next to it, everything else is left in `error` for an ErrorNotice.
 */
export function useApiForm<Input extends FieldValues, Output>(options: Options<Input, Output>) {
  const { schema, defaultValues, submit, inputOf = (field) => field, afterSave } = options;
  const form = useForm<Input, unknown, Output>({ resolver: zodResolver(schema), defaultValues });
  const mutation = useMutation({ mutationFn: submit });
  const { isDirty } = form.formState;

  const isInput = (name: string) => get(form.getValues(), name) !== undefined;
  const problems = mutation.error instanceof ApiError ? mutation.error.errors : [];
  const allNextToInputs =
    problems.length > 0 && problems.every(({ field }) => isInput(inputOf(field)));

  const save = async (values: Output) => {
    try {
      await mutation.mutateAsync(values);
      form.reset({ ...form.getValues(), ...afterSave });
    } catch (error) {
      if (!(error instanceof ApiError)) return;
      error.errors
        .map(({ field, message }) => ({ name: inputOf(field), message }))
        .filter(({ name }) => isInput(name))
        .forEach(({ name, message }, index) =>
          form.setError(name as Path<Input>, { message }, { shouldFocus: index === 0 }),
        );
    }
  };

  return {
    /** For a FormProvider or useWatch. */
    form,
    field: (name: Path<Input>) => inputProps(form, name),
    onSubmit: form.handleSubmit(save),
    isPending: mutation.isPending,
    isSuccess: mutation.isSuccess,
    /** Saved, and nothing changed since. */
    isSaved: mutation.isSuccess && !isDirty,
    error: allNextToInputs ? null : mutation.error,
  };
}
