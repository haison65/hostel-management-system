import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import { useForm, type DefaultValues, type FieldValues, type Path } from 'react-hook-form';
import type { z } from 'zod';
import { ApiError } from '../lib/api';

interface Options<Values extends FieldValues> {
  schema: z.ZodType<Values, Values>;
  defaultValues: DefaultValues<Values>;
  submit: (values: Values) => Promise<unknown>;
}

/**
 * A form that is checked in the browser and then sent to the API. Errors the server reports for a
 * field appear next to it, everything else is left in `error` for an ErrorNotice.
 */
export function useApiForm<Values extends FieldValues>(options: Options<Values>) {
  const { schema, defaultValues, submit } = options;
  const form = useForm<Values, unknown, Values>({ resolver: zodResolver(schema), defaultValues });
  const mutation = useMutation({ mutationFn: submit });
  const { errors } = form.formState;

  const fieldErrors = (error: unknown) =>
    error instanceof ApiError ? error.errors.filter(({ field }) => field in defaultValues) : [];

  return {
    /** Props for the Field with this name. */
    field: (name: Path<Values>) => ({
      ...form.register(name),
      error: errors[name]?.message as string | undefined,
    }),
    onSubmit: form.handleSubmit((values) =>
      mutation.mutateAsync(values).catch((error: unknown) => {
        fieldErrors(error).forEach(({ field, message }, index) =>
          form.setError(field as Path<Values>, { message }, { shouldFocus: index === 0 }),
        );
      }),
    ),
    isPending: mutation.isPending,
    isSuccess: mutation.isSuccess,
    error: fieldErrors(mutation.error).length > 0 ? null : mutation.error,
  };
}
