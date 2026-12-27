import { z } from 'zod';
import { Button } from '../../components/Button';
import { ErrorNotice } from '../../components/ErrorNotice';
import { CheckField, Field } from '../../components/Field';
import { useApiForm } from '../../components/useApiForm';
import { api } from '../../lib/api';
import { asText, dong, optional, required, wholeNumber } from '../../lib/fields';
import { useReload } from '../../lib/lists';
import type { Room } from './properties';
import { roomCodes } from './roomCodes';

const details = {
  floor: z.union([z.literal('').transform(() => null), wholeNumber(0, 200)]),
  baseRent: dong,
  maxOccupants: wholeNumber(1, 20),
  note: optional,
};

const newRooms = z
  .object({ first: required, last: z.string().trim(), ...details })
  .transform(({ first, last, ...rest }, context) => {
    const codes = roomCodes(first, last);
    if (codes) return { codes, ...rest };
    context.addIssue({
      code: 'custom',
      path: ['last'],
      message: 'Hai mã phải cùng dạng và cách nhau không quá 100 phòng. Ví dụ từ P101 đến P110.',
    });
    return z.NEVER;
  });

interface FormProps {
  /** The list the rooms are in. */
  path: string;
  onDone: () => void;
}

export function NewRoomsForm({ path, onDone }: FormProps) {
  const reload = useReload();
  const form = useApiForm({
    schema: newRooms,
    defaultValues: { first: '', last: '', floor: '', baseRent: '', maxOccupants: '4', note: '' },
    inputOf: (field) => (field.startsWith('codes') ? 'first' : field),
    submit: async (rooms) => {
      await api('POST', path, rooms);
      await reload(path);
      onDone();
    },
  });
  return (
    <form onSubmit={form.onSubmit} noValidate className="flex flex-col gap-4">
      <Field label="Mã phòng" autoComplete="off" {...form.field('first')} />
      <Field
        label="Đến phòng"
        autoComplete="off"
        hint="Để trống nếu chỉ thêm một phòng. Điền P110 để thêm cả dãy từ P101 đến P110."
        {...form.field('last')}
      />
      <Field label="Tầng" inputMode="numeric" {...form.field('floor')} />
      <Field
        label="Giá thuê"
        inputMode="numeric"
        hint="Đồng mỗi tháng"
        {...form.field('baseRent')}
      />
      <Field label="Số người tối đa" inputMode="numeric" {...form.field('maxOccupants')} />
      <Field label="Ghi chú" autoComplete="off" {...form.field('note')} />
      <ErrorNotice error={form.error} />
      <Button type="submit" disabled={form.isPending}>
        Lưu
      </Button>
    </form>
  );
}

const room = z.object({ code: required, ...details, maintenance: z.boolean() });

export function EditRoomForm({ path, room: old, onDone }: FormProps & { room: Room }) {
  const reload = useReload();
  const form = useApiForm({
    schema: room,
    defaultValues: {
      code: old.code,
      floor: asText(old.floor),
      baseRent: asText(old.baseRent),
      maxOccupants: asText(old.maxOccupants),
      note: old.note ?? '',
      maintenance: old.maintenance,
    },
    submit: async (changes) => {
      await api('PATCH', `/rooms/${old.id}`, changes);
      await reload(path);
      onDone();
    },
  });
  return (
    <form onSubmit={form.onSubmit} noValidate className="flex flex-col gap-4">
      <Field label="Mã phòng" autoComplete="off" {...form.field('code')} />
      <Field label="Tầng" inputMode="numeric" {...form.field('floor')} />
      <Field
        label="Giá thuê"
        inputMode="numeric"
        hint="Đồng mỗi tháng. Hợp đồng đã lập giữ giá cũ."
        {...form.field('baseRent')}
      />
      <Field label="Số người tối đa" inputMode="numeric" {...form.field('maxOccupants')} />
      <Field label="Ghi chú" autoComplete="off" {...form.field('note')} />
      <CheckField
        label="Đang bảo trì"
        hint="Phòng đang bảo trì không lập được hợp đồng mới"
        {...form.field('maintenance')}
      />
      <ErrorNotice error={form.error} />
      <Button type="submit" disabled={form.isPending}>
        Lưu
      </Button>
    </form>
  );
}
