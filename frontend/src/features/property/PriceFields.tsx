import { useFieldArray, useFormContext, useWatch, type Path } from 'react-hook-form';
import { Button } from '../../components/Button';
import { Field, SelectField } from '../../components/Field';
import { errorOf, inputProps } from '../../components/useApiForm';
import type { PriceValues } from './priceValues';

interface PriceFieldsProps {
  electricity: boolean;
  unit: string;
}

/** The inputs of a price, inside a form that has the PriceValues among its values. */
export function PriceFields({ electricity, unit }: PriceFieldsProps) {
  const form = useFormContext<PriceValues>();
  const { control } = form;
  const { fields, insert, remove } = useFieldArray({ control, name: 'tiers' });
  const model = useWatch({ control, name: 'model' });
  const field = (name: Path<PriceValues>) => inputProps(form, name);
  const tiersError = errorOf(form.formState.errors, 'tiers');
  const last = fields.length - 1;
  return (
    <>
      <Field label="Áp dụng từ ngày" type="date" {...field('effectiveFrom')} />
      {electricity && (
        <SelectField label="Kiểu giá" {...field('model')}>
          <option value="FLAT">Một giá</option>
          <option value="TIERED">Bậc thang theo số người</option>
        </SelectField>
      )}
      {model === 'FLAT' ? (
        <Field
          label="Đơn giá"
          inputMode="decimal"
          hint={`Đồng mỗi ${unit || 'đơn vị'}, là giá người thuê trả, đã gồm thuế`}
          {...field('unitPrice')}
        />
      ) : (
        <fieldset className="flex flex-col gap-4">
          <legend className="font-medium">Các bậc</legend>
          <p className="text-sm text-slate-600">
            Điền sẵn theo Quyết định 2892/QĐ-BCT, áp dụng từ 01/11/2026, chưa gồm thuế. Đối chiếu
            văn bản gốc trước khi dùng. Mỗi mức kWh tính cho 4 người, phòng ít hoặc nhiều người hơn
            thì hệ thống nhân theo số người.
          </p>
          {fields.map(({ id }, index) => (
            <div key={id} className="flex flex-col gap-2 border-l-4 border-slate-300 pl-3">
              {index === last ? (
                <p className="font-medium">Bậc {index + 1}: phần còn lại</p>
              ) : (
                <Field
                  label={`Bậc ${index + 1} đến`}
                  inputMode="decimal"
                  hint="kWh mỗi tháng"
                  {...field(`tiers.${index}.upTo`)}
                />
              )}
              <Field
                label={`Đơn giá bậc ${index + 1}`}
                inputMode="decimal"
                hint="Đồng mỗi kWh"
                {...field(`tiers.${index}.price`)}
              />
              {index !== last && (
                <Button variant="secondary" onClick={() => remove(index)}>
                  Xóa bậc {index + 1}
                </Button>
              )}
            </div>
          ))}
          {tiersError && <p className="text-sm text-red-700">{tiersError}</p>}
          <Button variant="secondary" onClick={() => insert(last, { upTo: '', price: '' })}>
            Thêm bậc
          </Button>
        </fieldset>
      )}
    </>
  );
}
