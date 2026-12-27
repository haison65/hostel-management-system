import { useQuery } from '@tanstack/react-query';
import { Link, useParams, useSearchParams } from 'react-router';
import { ConfirmButton } from '../../components/ConfirmButton';
import { Loaded } from '../../components/Loaded';
import { Page } from '../../components/Page';
import { TextLink } from '../../components/TextLink';
import { api } from '../../lib/api';
import { formatTime } from '../../lib/format';
import { itemQuery, useReload } from '../../lib/lists';
import { PROPERTIES, type Property } from './properties';
import { PropertyForm, type PropertyInput } from './PropertyForm';
import { RoomsTab } from './RoomsTab';
import { ServicesTab } from './ServicesTab';

const TABS = [
  { tab: 'rooms', label: 'Phòng' },
  { tab: 'services', label: 'Dịch vụ và giá' },
  { tab: 'settings', label: 'Cài đặt' },
];

/** FR-PROP-01 to FR-PROP-04. The tab is in the address, so going back and reloading keep it. */
export function PropertyPage() {
  const { id = '' } = useParams();
  const [search] = useSearchParams();
  const tab = search.get('tab') ?? 'rooms';
  const property = useQuery(itemQuery<Property>(`${PROPERTIES}/${id}`));
  return (
    <Page title={property.data?.name ?? 'Nhà trọ'} wide>
      <p>
        <TextLink to={PROPERTIES}>Tất cả nhà trọ</TextLink>
      </p>
      <Loaded query={property}>
        {(data) => (
          <>
            {data.archivedAt && (
              <p className="rounded-lg bg-slate-200 p-3">
                Nhà trọ này đã lưu trữ lúc {formatTime(data.archivedAt)}, chỉ còn để xem lại.
              </p>
            )}
            <nav aria-label="Các phần của nhà trọ" className="flex border-b border-slate-300">
              {TABS.map((entry) => (
                <Link
                  key={entry.tab}
                  to={`?tab=${entry.tab}`}
                  replace
                  aria-current={entry.tab === tab ? 'page' : undefined}
                  className="flex min-h-12 items-center border-b-4 border-transparent px-3 focus-visible:outline-2 focus-visible:outline-teal-700 aria-[current=page]:border-teal-700 aria-[current=page]:font-medium"
                >
                  {entry.label}
                </Link>
              ))}
            </nav>
            {tab === 'services' ? (
              <ServicesTab property={data} />
            ) : tab === 'settings' ? (
              <SettingsTab property={data} />
            ) : (
              <RoomsTab property={data} />
            )}
          </>
        )}
      </Loaded>
    </Page>
  );
}

function SettingsTab({ property }: { property: Property }) {
  const path = `${PROPERTIES}/${property.id}`;
  const reload = useReload();
  const change = async (input: PropertyInput) => {
    await api('PATCH', path, input);
    await reload(path, PROPERTIES);
  };
  const archive = async () => {
    await api('POST', `${path}/archive`);
    await reload(path, PROPERTIES);
  };
  if (property.archivedAt) {
    return (
      <p>
        {property.address}. Chốt ngày {property.billingDay} hằng tháng, trả trong {property.dueDays}{' '}
        ngày.
      </p>
    );
  }
  return (
    <div className="flex max-w-md flex-col gap-6">
      <PropertyForm property={property} submit={change} />
      <ConfirmButton label="Lưu trữ nhà trọ" confirm="Lưu trữ" action={archive}>
        {property.name} sẽ chuyển xuống cuối danh sách và chỉ còn để xem lại. Hiện chưa có cách mở
        lại nhà trọ đã lưu trữ.
      </ConfirmButton>
    </div>
  );
}
