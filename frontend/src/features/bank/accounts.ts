import { listQuery } from '../../lib/lists';

export interface BankAccount {
  id: string;
  bankBin: string;
  bankName: string;
  accountNumber: string;
  accountHolder: string;
  active: boolean;
  lastWebhookAt: string | null;
  webhookUrl: string;
  /** Only in the answer that made it (FR-PROP-05). */
  webhookSecret?: string;
}

interface Bank {
  bin: string;
  shortName: string;
  name: string;
}

export const ACCOUNTS = '/bank-accounts';

/** For choosing one, so a single page has to be enough. */
export const accountChoices = listQuery<BankAccount>(ACCOUNTS, 0, 100);

export const banksQuery = { ...listQuery<Bank>('/banks', 0, 100), staleTime: Infinity };

export const nameOf = (account: BankAccount) =>
  `${account.bankName} ${account.accountNumber}, ${account.accountHolder}`;
