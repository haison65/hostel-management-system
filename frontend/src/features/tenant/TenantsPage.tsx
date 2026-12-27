import { useNavigate } from 'react-router';
import { Opener } from '../../components/Opener';
import { Page } from '../../components/Page';
import { PagedList } from '../../components/PagedList';
import { TextLink } from '../../components/TextLink';
import { api } from '../../lib/api';
import { InviteState } from './InviteState';
import { TenantForm, type TenantInput } from './TenantForm';
import { TENANTS, type Tenant } from './tenants';

/** FR-CONT-01 */
export function TenantsPage() {
  const navigate = useNavigate();
  const create = async (input: TenantInput) => {
    const { id } = await api<Tenant>('POST', TENANTS, input);
    await navigate(`${TENANTS}/${id}`);
  };
  return (
    <Page title="Người thuê" wide>
      <Opener label="Thêm người thuê" variant="primary">
        {() => <TenantForm submit={create} />}
      </Opener>
      <PagedList<Tenant>
        path={TENANTS}
        empty="Chưa có người thuê nào. Thêm hồ sơ người đứng tên thuê phòng để mời vào hệ thống và lập hợp đồng."
      >
        {(tenant) => (
          <div className="flex justify-between gap-2">
            <div>
              <TextLink to={`${TENANTS}/${tenant.id}`}>{tenant.fullName}</TextLink>
              {tenant.phone && <p>{tenant.phone}</p>}
            </div>
            <InviteState tenant={tenant} />
          </div>
        )}
      </PagedList>
    </Page>
  );
}
