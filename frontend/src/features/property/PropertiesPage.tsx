import { useNavigate } from 'react-router';
import { Badge } from '../../components/Badge';
import { Opener } from '../../components/Opener';
import { Page } from '../../components/Page';
import { PagedList } from '../../components/PagedList';
import { TextLink } from '../../components/TextLink';
import { api } from '../../lib/api';
import { PROPERTIES, type Property } from './properties';
import { PropertyForm, type PropertyInput } from './PropertyForm';

/** FR-PROP-01 */
export function PropertiesPage() {
  const navigate = useNavigate();
  const create = async (input: PropertyInput) => {
    const { id } = await api<Property>('POST', PROPERTIES, input);
    await navigate(`${PROPERTIES}/${id}`);
  };
  return (
    <Page title="Nhà trọ" wide>
      <Opener label="Thêm nhà trọ" variant="primary">
        {() => <PropertyForm submit={create} />}
      </Opener>
      <PagedList<Property>
        path={PROPERTIES}
        empty="Chưa có nhà trọ nào. Thêm nhà trọ đầu tiên, rồi thêm phòng và dịch vụ."
      >
        {({ id, name, address, billingDay, dueDays, archivedAt }) => (
          <div className="flex justify-between gap-2">
            <div>
              <TextLink to={`${PROPERTIES}/${id}`}>{name}</TextLink>
              <p>{address}</p>
              <p className="text-slate-600">
                Chốt ngày {billingDay} hằng tháng, trả trong {dueDays} ngày
              </p>
            </div>
            {archivedAt && <Badge>Đã lưu trữ</Badge>}
          </div>
        )}
      </PagedList>
    </Page>
  );
}
