import { Badge } from '../../components/Badge';
import type { Tenant } from './tenants';

export function InviteState({ tenant }: { tenant: Tenant }) {
  if (tenant.hasAccount) return <Badge color="green">Đã có tài khoản</Badge>;
  if (!tenant.email) return <Badge color="amber">Chưa có email</Badge>;
  return <Badge>Chưa có tài khoản</Badge>;
}
