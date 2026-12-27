export interface Tenant {
  id: string;
  fullName: string;
  phone: string | null;
  email: string | null;
  idNumberLast4: string | null;
  consentAt: string | null;
  hasAccount: boolean;
}

export const TENANTS = '/tenants';
