export interface Property {
  id: string;
  name: string;
  address: string;
  billingDay: number;
  dueDays: number;
  holdHours: number;
  bankAccountId: string | null;
  archivedAt: string | null;
}

export interface Room {
  id: string;
  code: string;
  floor: number | null;
  baseRent: number;
  maxOccupants: number;
  maintenance: boolean;
  note: string | null;
  status: 'VACANT' | 'PENDING' | 'OCCUPIED' | 'MAINTENANCE';
}

export type ServiceKind = 'METERED' | 'FIXED' | 'PER_PERSON';

/** A service of a property, such as electricity or parking. */
export interface Service {
  id: string;
  name: string;
  kind: ServiceKind;
  utility: 'ELECTRICITY' | 'WATER' | null;
  unit: string;
  active: boolean;
  /** Null if the first price starts in the future. */
  currentPrice: Price | null;
}

export interface Price {
  id: string;
  effectiveFrom: string;
  model: 'FLAT' | 'TIERED';
  unitPrice: number | null;
  tiers: Tier[] | null;
  /** BR-24 */
  warning: string | null;
}

export interface Tier {
  /** Null in the last tier. */
  upTo: number | null;
  price: number;
}

export const PROPERTIES = '/properties';
export const roomsOf = (propertyId: string) => `${PROPERTIES}/${propertyId}/rooms`;
export const servicesOf = (propertyId: string) => `${PROPERTIES}/${propertyId}/services`;
export const pricesOf = (serviceId: string) => `/services/${serviceId}/prices`;
