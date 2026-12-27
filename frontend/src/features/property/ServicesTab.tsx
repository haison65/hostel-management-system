import { useMutation } from '@tanstack/react-query';
import { Actions } from '../../components/Actions';
import { Badge } from '../../components/Badge';
import { Button } from '../../components/Button';
import { ConfirmButton } from '../../components/ConfirmButton';
import { ErrorNotice } from '../../components/ErrorNotice';
import { Opener } from '../../components/Opener';
import { PagedList } from '../../components/PagedList';
import { api } from '../../lib/api';
import { useReload } from '../../lib/lists';
import { PriceHistory } from './PriceHistory';
import { PriceText } from './PriceText';
import { servicesOf, type Property, type Service } from './properties';
import { NewServiceForm, RenameServiceForm } from './ServiceForms';

const KINDS = {
  METERED: 'Theo đồng hồ',
  FIXED: 'Theo số lượng cố định',
  PER_PERSON: 'Theo số người ở',
};

/** FR-PROP-03, FR-PROP-04 */
export function ServicesTab({ property }: { property: Property }) {
  const editable = !property.archivedAt;
  return (
    <>
      {editable && (
        <Opener label="Thêm dịch vụ" variant="primary">
          {(close) => <NewServiceForm propertyId={property.id} onDone={close} />}
        </Opener>
      )}
      <PagedList<Service>
        path={servicesOf(property.id)}
        size={100}
        empty="Chưa có dịch vụ nào. Thêm điện, nước và các khoản thu hằng tháng khác cùng đơn giá."
      >
        {(service) => <Entry propertyId={property.id} service={service} editable={editable} />}
      </PagedList>
    </>
  );
}

interface EntryProps {
  propertyId: string;
  service: Service;
  editable: boolean;
}

function Entry({ propertyId, service, editable }: EntryProps) {
  const reload = useReload();
  const { id, name, active, unit, currentPrice } = service;
  const setActive = async (active: boolean) => {
    await api('PATCH', `/services/${id}`, { active });
    await reload(servicesOf(propertyId));
  };
  const useAgain = useMutation({ mutationFn: () => setActive(true) });
  return (
    <>
      <div className="flex justify-between gap-2">
        <h2 className="text-lg font-semibold">{name}</h2>
        {!active && <Badge>Ngừng dùng</Badge>}
      </div>
      <p className="text-slate-600">{KINDS[service.kind]}</p>
      {currentPrice ? (
        <PriceText price={currentPrice} unit={unit} />
      ) : (
        <p>Hôm nay chưa có giá áp dụng. Xem các giá để biết ngày bắt đầu.</p>
      )}
      <Actions>
        <Opener label="Các giá" name={`Giá của ${name}`}>
          {() => <PriceHistory propertyId={propertyId} service={service} editable={editable} />}
        </Opener>
        {editable && (
          <Opener label="Đổi tên" name={`Đổi tên ${name}`}>
            {(close) => (
              <RenameServiceForm propertyId={propertyId} service={service} onDone={close} />
            )}
          </Opener>
        )}
        {editable && active && (
          <ConfirmButton
            label="Ngừng dùng"
            name={`Ngừng dùng ${name}`}
            confirm="Ngừng dùng"
            action={() => setActive(false)}
          >
            {name} sẽ không còn chọn được cho hợp đồng mới. Các giá và hóa đơn cũ vẫn giữ nguyên.
          </ConfirmButton>
        )}
        {editable && !active && (
          <Button
            variant="secondary"
            aria-label={`Dùng lại ${name}`}
            disabled={useAgain.isPending}
            onClick={() => useAgain.mutate()}
          >
            Dùng lại
          </Button>
        )}
      </Actions>
      <ErrorNotice error={useAgain.error} />
    </>
  );
}
