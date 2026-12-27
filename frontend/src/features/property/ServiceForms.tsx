import { FormProvider, useWatch } from 'react-hook-form';
import { z } from 'zod';
import { Button } from '../../components/Button';
import { ErrorNotice } from '../../components/ErrorNotice';
import { Field, SelectField } from '../../components/Field';
import { useApiForm } from '../../components/useApiForm';
import { api } from '../../lib/api';
import { required } from '../../lib/fields';
import { today } from '../../lib/format';
import { useReload } from '../../lib/lists';
import { PriceFields } from './PriceFields';
import { priceSchema, priceValues } from './priceValues';
import { servicesOf, type Service, type ServiceKind } from './properties';

type Type = 'ELECTRICITY' | 'WATER' | 'OTHER';

const NAMES: Record<Type, string> = { ELECTRICITY: 'Điện', WATER: 'Nước', OTHER: '' };

function unitOf(type: Type, kind: ServiceKind) {
  if (kind === 'PER_PERSON') return 'người';
  if (kind === 'FIXED') return '';
  return { ELECTRICITY: 'kWh', WATER: 'm³', OTHER: '' }[type];
}

const about = z
  .object({
    type: z.enum(['ELECTRICITY', 'WATER', 'OTHER']),
    name: required,
    kind: z.enum(['METERED', 'FIXED', 'PER_PERSON']),
    unit: required,
  })
  .transform(({ type, ...rest }) => ({ ...rest, utility: type === 'OTHER' ? null : type }));

const schema = z.intersection(
  about,
  priceSchema.transform((price) => ({ price })),
);

interface FormProps {
  propertyId: string;
  onDone: () => void;
}

/** A service together with its first price (FR-PROP-03). */
export function NewServiceForm({ propertyId, onDone }: FormProps) {
  const reload = useReload();
  const path = servicesOf(propertyId);
  const form = useApiForm({
    schema,
    defaultValues: {
      type: 'ELECTRICITY',
      name: NAMES.ELECTRICITY,
      kind: 'METERED',
      unit: unitOf('ELECTRICITY', 'METERED'),
      ...priceValues(`${today().slice(0, 8)}01`),
    },
    inputOf: (field) => field.replace(/^price\./, ''),
    submit: async (service) => {
      await api('POST', path, service);
      await reload(path);
      onDone();
    },
  });
  const { control, setValue } = form.form;
  const [type, kind, unit] = useWatch({ control, name: ['type', 'kind', 'unit'] });

  const typeField = form.field('type');
  const chooseType = (next: Type) => {
    setValue('name', NAMES[next]);
    setValue('kind', 'METERED');
    setValue('unit', unitOf(next, 'METERED'));
    setValue('model', 'FLAT');
  };
  const kindField = form.field('kind');
  return (
    <FormProvider {...form.form}>
      <form onSubmit={form.onSubmit} noValidate className="flex flex-col gap-4">
        <SelectField
          label="Loại dịch vụ"
          {...typeField}
          onChange={async (event) => {
            await typeField.onChange(event);
            chooseType(event.target.value as Type);
          }}
        >
          <option value="ELECTRICITY">Điện</option>
          <option value="WATER">Nước</option>
          <option value="OTHER">Khác, ví dụ internet, vệ sinh, giữ xe</option>
        </SelectField>
        <Field label="Tên dịch vụ" autoComplete="off" {...form.field('name')} />
        {type !== 'ELECTRICITY' && (
          <>
            <SelectField
              label="Cách tính"
              {...kindField}
              onChange={async (event) => {
                await kindField.onChange(event);
                setValue('unit', unitOf(type, event.target.value as ServiceKind));
              }}
            >
              <option value="METERED">Theo đồng hồ</option>
              <option value="PER_PERSON">Theo số người ở</option>
              <option value="FIXED">Theo số lượng cố định</option>
            </SelectField>
            <Field
              label="Đơn vị"
              autoComplete="off"
              hint={kind === 'FIXED' ? 'Ví dụ phòng, xe' : undefined}
              {...form.field('unit')}
            />
          </>
        )}
        <PriceFields electricity={type === 'ELECTRICITY'} unit={unit} />
        <ErrorNotice error={form.error} />
        <Button type="submit" disabled={form.isPending}>
          Lưu
        </Button>
      </form>
    </FormProvider>
  );
}

const rename = z.object({ name: required });

export function RenameServiceForm({
  propertyId,
  service,
  onDone,
}: FormProps & { service: Service }) {
  const reload = useReload();
  const form = useApiForm({
    schema: rename,
    defaultValues: { name: service.name },
    submit: async (changes) => {
      await api('PATCH', `/services/${service.id}`, changes);
      await reload(servicesOf(propertyId));
      onDone();
    },
  });
  return (
    <form onSubmit={form.onSubmit} noValidate className="flex flex-col gap-4">
      <Field label="Tên dịch vụ" autoComplete="off" {...form.field('name')} />
      <ErrorNotice error={form.error} />
      <Button type="submit" disabled={form.isPending}>
        Lưu
      </Button>
    </form>
  );
}
