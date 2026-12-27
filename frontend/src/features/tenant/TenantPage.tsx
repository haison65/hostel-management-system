import { useMutation, useQuery } from '@tanstack/react-query';
import { useParams } from 'react-router';
import { Button } from '../../components/Button';
import { ErrorNotice } from '../../components/ErrorNotice';
import { Loaded } from '../../components/Loaded';
import { Page } from '../../components/Page';
import { TextLink } from '../../components/TextLink';
import { api } from '../../lib/api';
import { formatTime } from '../../lib/format';
import { itemQuery, useReload } from '../../lib/lists';
import { InviteState } from './InviteState';
import { TenantForm, type TenantInput } from './TenantForm';
import { TENANTS, type Tenant } from './tenants';

/** FR-CONT-01, FR-AUTH-03. P8 adds taking the personal data away (NFR-PRI-02). */
export function TenantPage() {
  const { id = '' } = useParams();
  const path = `${TENANTS}/${id}`;
  const tenant = useQuery(itemQuery<Tenant>(path));
  const reload = useReload();
  const change = async (input: TenantInput) => {
    await api('PATCH', path, input);
    await reload(path, TENANTS);
  };
  return (
    <Page title={tenant.data?.fullName ?? 'Người thuê'}>
      <p>
        <TextLink to={TENANTS}>Tất cả người thuê</TextLink>
      </p>
      <Loaded query={tenant}>
        {(data) => (
          <>
            <Invitation tenant={data} />
            <h2 className="text-lg font-semibold">Hồ sơ</h2>
            {data.consentAt && (
              <p className="text-slate-600">
                Đồng ý cho lưu thông tin lúc {formatTime(data.consentAt)}
              </p>
            )}
            <TenantForm key={data.id} tenant={data} submit={change} />
          </>
        )}
      </Loaded>
    </Page>
  );
}

function Invitation({ tenant }: { tenant: Tenant }) {
  const invite = useMutation({ mutationFn: () => api('POST', `${TENANTS}/${tenant.id}/invite`) });
  return (
    <section aria-labelledby="account" className="flex flex-col items-start gap-3">
      <h2 id="account" className="text-lg font-semibold">
        Tài khoản xem hóa đơn
      </h2>
      <InviteState tenant={tenant} />
      {!tenant.hasAccount && !tenant.email && (
        <p>Nhập email vào hồ sơ rồi lưu, sau đó gửi được lời mời.</p>
      )}
      {!tenant.hasAccount && tenant.email && (
        <Button variant="secondary" disabled={invite.isPending} onClick={() => invite.mutate()}>
          Gửi lời mời
        </Button>
      )}
      {invite.isSuccess && (
        <p role="status">Đã gửi lời mời tới {tenant.email}. Liên kết dùng được trong 72 giờ.</p>
      )}
      <ErrorNotice error={invite.error} />
    </section>
  );
}
