import { FormProvider } from 'react-hook-form';
import { Actions } from '../../components/Actions';
import { Button } from '../../components/Button';
import { ConfirmButton } from '../../components/ConfirmButton';
import { ErrorNotice } from '../../components/ErrorNotice';
import { Opener } from '../../components/Opener';
import { PagedList } from '../../components/PagedList';
import { useApiForm } from '../../components/useApiForm';
import { api } from '../../lib/api';
import { formatDate, today } from '../../lib/format';
import { useReload } from '../../lib/lists';
import { PriceFields } from './PriceFields';
import { PriceText } from './PriceText';
import { priceSchema, priceValues } from './priceValues';
import { pricesOf, servicesOf, type Price, type Service } from './properties';

interface PriceHistoryProps {
  propertyId: string;
  service: Service;
  editable: boolean;
}

/** FR-PROP-03: a new price is a new entry, so the old ones stay for the old invoices. */
export function PriceHistory({ propertyId, service, editable }: PriceHistoryProps) {
  const reload = useReload();
  const path = pricesOf(service.id);
  const send = async (method: string, path: string, body?: unknown) => {
    await api(method, path, body);
    await reload(pricesOf(service.id), servicesOf(propertyId));
  };
  return (
    <>
      <p>
        {service.kind === 'METERED'
          ? 'Mỗi lần chốt dùng giá của ngày ghi chỉ số trước, nên giá đổi giữa kỳ có hiệu lực từ kỳ kế tiếp.'
          : 'Mỗi tháng dùng giá của ngày đầu tháng.'}
      </p>
      {editable && (
        <Opener label="Thêm giá mới">
          {(close) => (
            <PriceForm
              service={service}
              submit={(price) => send('POST', path, price)}
              onDone={close}
            />
          )}
        </Opener>
      )}
      <PagedList<Price> path={path} empty="Chưa có giá nào. Thêm giá để tính được tiền.">
        {(price) => {
          const from = formatDate(price.effectiveFrom);
          return (
            <>
              <h3 className="font-semibold">Từ {from}</h3>
              <PriceText price={price} unit={service.unit} />
              {editable && (
                <Actions>
                  <Opener label="Sửa giá" name={`Sửa giá từ ${from}`}>
                    {(close) => (
                      <PriceForm
                        service={service}
                        price={price}
                        submit={(changes) => send('PATCH', `/prices/${price.id}`, changes)}
                        onDone={close}
                      />
                    )}
                  </Opener>
                  <ConfirmButton
                    label="Xóa"
                    name={`Xóa giá từ ${from}`}
                    confirm="Xóa giá"
                    action={() => send('DELETE', `/prices/${price.id}`)}
                  >
                    Từ {from}, tiền {service.name} sẽ tính theo giá trước đó. Nếu không còn giá nào
                    trước đó thì chưa lập được hóa đơn.
                  </ConfirmButton>
                </Actions>
              )}
            </>
          );
        }}
      </PagedList>
    </>
  );
}

interface PriceFormProps {
  service: Service;
  /** Missing for a new one. */
  price?: Price;
  submit: (price: unknown) => Promise<void>;
  onDone: () => void;
}

function PriceForm({ service, price, submit, onDone }: PriceFormProps) {
  const form = useApiForm({
    schema: priceSchema,
    defaultValues: priceValues(today(), price),
    submit: async (values) => {
      await submit(values);
      onDone();
    },
  });
  return (
    <FormProvider {...form.form}>
      <form onSubmit={form.onSubmit} noValidate className="flex flex-col gap-4">
        <PriceFields electricity={service.utility === 'ELECTRICITY'} unit={service.unit} />
        <ErrorNotice error={form.error} />
        <Button type="submit" disabled={form.isPending}>
          Lưu
        </Button>
      </form>
    </FormProvider>
  );
}
