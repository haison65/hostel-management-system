-- QLPT, lược đồ phiên bản 1 (PostgreSQL 17 trở lên)

CREATE TABLE users (
  id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  role          text NOT NULL CHECK (role IN ('OWNER','TENANT')),
  email         text NOT NULL,
  password_hash text NOT NULL,
  full_name     text NOT NULL,
  phone         text,
  status        text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','LOCKED')),
  created_at    timestamptz NOT NULL DEFAULT now(),
  updated_at    timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_users_email ON users (lower(email));

CREATE TABLE refresh_tokens (
  id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id    uuid NOT NULL REFERENCES users(id),
  family_id  uuid NOT NULL,
  token_hash text NOT NULL UNIQUE,
  expires_at timestamptz NOT NULL,
  used_at    timestamptz,
  revoked_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_refresh_family ON refresh_tokens (family_id);

CREATE TABLE bank_accounts (
  id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id           uuid NOT NULL REFERENCES users(id),
  bank_bin           text NOT NULL CHECK (bank_bin ~ '^[0-9]{6}$'),
  bank_name          text NOT NULL,
  account_number     text NOT NULL CHECK (account_number ~ '^[A-Za-z0-9]{1,19}$'),
  account_holder     text NOT NULL,
  webhook_secret_enc bytea NOT NULL,
  active             boolean NOT NULL DEFAULT true,
  last_webhook_at    timestamptz,
  created_at         timestamptz NOT NULL DEFAULT now(),
  updated_at         timestamptz NOT NULL DEFAULT now(),
  UNIQUE (owner_id, bank_bin, account_number)
);

CREATE TABLE properties (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id        uuid NOT NULL REFERENCES users(id),
  name            text NOT NULL,
  address         text NOT NULL,
  billing_day     smallint NOT NULL DEFAULT 1 CHECK (billing_day BETWEEN 1 AND 28),
  due_days        smallint NOT NULL DEFAULT 5 CHECK (due_days BETWEEN 1 AND 30),
  hold_hours      smallint NOT NULL DEFAULT 48 CHECK (hold_hours BETWEEN 1 AND 720),
  bank_account_id uuid REFERENCES bank_accounts(id),
  archived_at     timestamptz,
  created_at      timestamptz NOT NULL DEFAULT now(),
  updated_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_properties_owner ON properties (owner_id);

CREATE TABLE rooms (
  id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  property_id   uuid NOT NULL REFERENCES properties(id),
  code          text NOT NULL,
  floor         smallint,
  base_rent     bigint NOT NULL CHECK (base_rent >= 0),
  max_occupants smallint NOT NULL DEFAULT 4 CHECK (max_occupants BETWEEN 1 AND 20),
  maintenance   boolean NOT NULL DEFAULT false,
  note          text,
  archived_at   timestamptz,
  created_at    timestamptz NOT NULL DEFAULT now(),
  updated_at    timestamptz NOT NULL DEFAULT now(),
  UNIQUE (property_id, code)
);

CREATE TABLE services (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  property_id uuid NOT NULL REFERENCES properties(id),
  name        text NOT NULL,
  kind        text NOT NULL CHECK (kind IN ('METERED','FIXED','PER_PERSON')),
  utility     text CHECK (utility IN ('ELECTRICITY','WATER')),
  unit        text NOT NULL,
  active      boolean NOT NULL DEFAULT true,
  created_at  timestamptz NOT NULL DEFAULT now(),
  UNIQUE (property_id, name),
  CHECK (utility IS DISTINCT FROM 'ELECTRICITY' OR kind = 'METERED')
);

CREATE TABLE service_prices (
  id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  service_id     uuid NOT NULL REFERENCES services(id),
  effective_from date NOT NULL,
  model          text NOT NULL CHECK (model IN ('FLAT','TIERED')),
  unit_price     numeric(12,2),
  tiers          jsonb,
  created_by     uuid REFERENCES users(id),
  created_at     timestamptz NOT NULL DEFAULT now(),
  UNIQUE (service_id, effective_from),
  CHECK (CASE model
           WHEN 'FLAT' THEN unit_price IS NOT NULL AND unit_price >= 0 AND tiers IS NULL
           ELSE unit_price IS NULL AND tiers IS NOT NULL AND jsonb_typeof(tiers) = 'array'
         END)
);

CREATE TABLE tenants (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id        uuid NOT NULL REFERENCES users(id),
  user_id         uuid REFERENCES users(id),
  full_name       text NOT NULL,
  phone           text,
  email           text,
  id_number_enc   bytea,
  id_number_last4 text CHECK (id_number_last4 ~ '^[0-9]{4}$'),
  consent_at      timestamptz,
  anonymized_at   timestamptz,
  created_at      timestamptz NOT NULL DEFAULT now(),
  updated_at      timestamptz NOT NULL DEFAULT now(),
  UNIQUE (owner_id, user_id)
);
CREATE INDEX ix_tenants_owner ON tenants (owner_id);

CREATE TABLE one_time_tokens (
  id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  purpose    text NOT NULL CHECK (purpose IN ('TENANT_INVITE','PASSWORD_RESET')),
  user_id    uuid REFERENCES users(id),
  tenant_id  uuid REFERENCES tenants(id),
  token_hash text NOT NULL UNIQUE,
  expires_at timestamptz NOT NULL,
  used_at    timestamptz,
  created_at timestamptz NOT NULL DEFAULT now(),
  CHECK (CASE purpose WHEN 'TENANT_INVITE' THEN tenant_id IS NOT NULL ELSE user_id IS NOT NULL END)
);

CREATE TABLE contracts (
  id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id       uuid NOT NULL REFERENCES users(id),
  room_id        uuid NOT NULL REFERENCES rooms(id),
  tenant_id      uuid NOT NULL REFERENCES tenants(id),
  status         text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','ACTIVE','ENDED','CANCELLED')),
  start_date     date NOT NULL,
  billing_from   date NOT NULL,
  end_date       date,
  move_out_date  date,
  monthly_rent   bigint NOT NULL CHECK (monthly_rent >= 0),
  deposit_amount bigint NOT NULL DEFAULT 0 CHECK (deposit_amount >= 0),
  holding_amount bigint NOT NULL DEFAULT 0,
  hold_until     timestamptz,
  forfeit_on_early_exit boolean NOT NULL DEFAULT false,
  occupant_count smallint NOT NULL CHECK (occupant_count BETWEEN 1 AND 20),
  note           text,
  activated_at   timestamptz,
  ended_at       timestamptz,
  cancelled_at   timestamptz,
  cancel_reason  text CHECK (cancel_reason IN ('HOLD_EXPIRED','TENANT_WITHDREW','OWNER_WITHDREW','MUTUAL')),
  created_at     timestamptz NOT NULL DEFAULT now(),
  updated_at     timestamptz NOT NULL DEFAULT now(),
  CHECK (billing_from >= start_date),
  CHECK (end_date IS NULL OR end_date >= start_date),
  CHECK (move_out_date IS NULL OR move_out_date >= billing_from),
  CHECK (holding_amount BETWEEN 0 AND deposit_amount AND (holding_amount > 0) = (deposit_amount > 0)),
  CHECK (hold_until IS NULL OR deposit_amount > 0),
  CHECK (NOT forfeit_on_early_exit OR end_date IS NOT NULL),
  CHECK ((status = 'CANCELLED') = (cancel_reason IS NOT NULL))
);
CREATE UNIQUE INDEX uq_contract_active_room  ON contracts (room_id) WHERE status = 'ACTIVE';
CREATE UNIQUE INDEX uq_contract_pending_room ON contracts (room_id) WHERE status = 'PENDING';
CREATE INDEX ix_contracts_owner_status ON contracts (owner_id, status);
CREATE INDEX ix_contracts_tenant ON contracts (tenant_id);

CREATE TABLE contract_services (
  contract_id uuid NOT NULL REFERENCES contracts(id),
  service_id  uuid NOT NULL REFERENCES services(id),
  quantity    numeric(12,2) NOT NULL DEFAULT 1 CHECK (quantity > 0),
  PRIMARY KEY (contract_id, service_id)
);

CREATE TABLE meter_readings (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  contract_id     uuid NOT NULL REFERENCES contracts(id),
  service_id      uuid NOT NULL REFERENCES services(id),
  kind            text NOT NULL CHECK (kind IN ('INITIAL','MONTHLY','FINAL')),
  period          text NOT NULL CHECK (period ~ '^[0-9]{4}-(0[1-9]|1[0-2])$'),
  reading_date    date NOT NULL,
  previous_value  numeric(12,2) NOT NULL CHECK (previous_value >= 0),
  current_value   numeric(12,2) NOT NULL CHECK (current_value >= 0),
  replaced        boolean NOT NULL DEFAULT false,
  old_final_value numeric(12,2),
  new_start_value numeric(12,2),
  consumption     numeric(12,2) GENERATED ALWAYS AS (
    CASE WHEN replaced
         THEN (old_final_value - previous_value) + (current_value - new_start_value)
         ELSE current_value - previous_value END) STORED,
  recorded_by     uuid REFERENCES users(id),
  created_at      timestamptz NOT NULL DEFAULT now(),
  updated_at      timestamptz NOT NULL DEFAULT now(),
  UNIQUE (contract_id, service_id, kind, period),
  CHECK (CASE WHEN replaced
              THEN old_final_value IS NOT NULL AND new_start_value IS NOT NULL
                   AND old_final_value >= previous_value AND current_value >= new_start_value
              ELSE old_final_value IS NULL AND new_start_value IS NULL
                   AND current_value >= previous_value END)
);
CREATE UNIQUE INDEX uq_reading_initial ON meter_readings (contract_id, service_id) WHERE kind = 'INITIAL';
CREATE UNIQUE INDEX uq_reading_final   ON meter_readings (contract_id, service_id) WHERE kind = 'FINAL';

CREATE TABLE invoices (
  id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id     uuid NOT NULL REFERENCES users(id),
  contract_id  uuid NOT NULL REFERENCES contracts(id),
  type         text NOT NULL CHECK (type IN ('DEPOSIT','MONTHLY','SETTLEMENT')),
  period       text NOT NULL CHECK (period ~ '^[0-9]{4}-(0[1-9]|1[0-2])$'),
  status       text NOT NULL DEFAULT 'DRAFT'
               CHECK (status IN ('DRAFT','ISSUED','PARTIALLY_PAID','PAID','VOID')),
  issue_date   date,
  due_date     date,
  total_amount bigint NOT NULL DEFAULT 0,
  paid_amount  bigint NOT NULL DEFAULT 0 CHECK (paid_amount >= 0),
  payment_code text UNIQUE CHECK (payment_code ~ '^PT[0-9]{8}$'),
  void_reason  text,
  voided_at    timestamptz,
  created_at   timestamptz NOT NULL DEFAULT now(),
  updated_at   timestamptz NOT NULL DEFAULT now(),
  CHECK (status = 'DRAFT' OR (issue_date IS NOT NULL AND due_date IS NOT NULL
                              AND payment_code IS NOT NULL AND total_amount >= 0)),
  CHECK (CASE status
           WHEN 'PAID'           THEN paid_amount = total_amount
           WHEN 'PARTIALLY_PAID' THEN paid_amount > 0 AND paid_amount < total_amount
           ELSE paid_amount = 0 END),
  CHECK ((status = 'VOID') = (void_reason IS NOT NULL))
);
CREATE UNIQUE INDEX uq_invoice_live ON invoices (contract_id, type, period) WHERE status <> 'VOID';
CREATE INDEX ix_invoices_owner_period ON invoices (owner_id, period, status);
CREATE INDEX ix_invoices_open_due ON invoices (due_date) WHERE status IN ('ISSUED','PARTIALLY_PAID');

CREATE TABLE invoice_lines (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  invoice_id  uuid NOT NULL REFERENCES invoices(id) ON DELETE CASCADE,
  kind        text NOT NULL CHECK (kind IN ('RENT','METERED','FIXED','PER_PERSON','ADJUSTMENT','CHARGE','DEPOSIT')),
  service_id  uuid REFERENCES services(id),
  reading_id  uuid REFERENCES meter_readings(id),
  price_id    uuid REFERENCES service_prices(id),
  description text NOT NULL,
  quantity    numeric(12,2) NOT NULL DEFAULT 1,
  unit_price  numeric(12,2),
  amount      bigint NOT NULL,
  detail      jsonb,
  sort_order  smallint NOT NULL DEFAULT 0,
  CHECK (kind = 'ADJUSTMENT' OR amount >= 0)
);
CREATE INDEX ix_lines_invoice ON invoice_lines (invoice_id);

CREATE TABLE bank_transactions (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id        uuid NOT NULL REFERENCES users(id),
  bank_account_id uuid NOT NULL REFERENCES bank_accounts(id),
  provider_tx_id  bigint NOT NULL CHECK (provider_tx_id > 0),
  reference_code  text,
  transacted_at   timestamptz NOT NULL,
  amount          bigint NOT NULL CHECK (amount > 0),
  content         text NOT NULL,
  detected_code   text,
  status          text NOT NULL DEFAULT 'UNMATCHED' CHECK (status IN ('UNMATCHED','MATCHED','IGNORED')),
  contract_id     uuid REFERENCES contracts(id),
  matched_by      uuid REFERENCES users(id),
  matched_at      timestamptz,
  ignore_reason   text,
  raw_payload     jsonb NOT NULL,
  received_at     timestamptz NOT NULL DEFAULT now(),
  UNIQUE (bank_account_id, provider_tx_id),
  CHECK ((status = 'MATCHED') = (contract_id IS NOT NULL)),
  CHECK ((status = 'IGNORED') = (ignore_reason IS NOT NULL))
);
CREATE INDEX ix_banktx_owner_status ON bank_transactions (owner_id, status, transacted_at DESC);

CREATE TABLE payments (
  id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  invoice_id          uuid NOT NULL REFERENCES invoices(id),
  method              text NOT NULL CHECK (method IN ('BANK_TRANSFER','CASH','MANUAL_TRANSFER','CREDIT','DEPOSIT')),
  amount              bigint NOT NULL CHECK (amount > 0),
  bank_transaction_id uuid REFERENCES bank_transactions(id),
  paid_on             date NOT NULL,
  note                text,
  recorded_by         uuid REFERENCES users(id),
  idempotency_key     uuid UNIQUE,
  created_at          timestamptz NOT NULL DEFAULT now(),
  reversed_at         timestamptz,
  reversed_by         uuid REFERENCES users(id),
  reversal_reason     text,
  CHECK ((method = 'BANK_TRANSFER') = (bank_transaction_id IS NOT NULL)),
  CHECK (method NOT IN ('CASH','MANUAL_TRANSFER') OR (recorded_by IS NOT NULL AND idempotency_key IS NOT NULL)),
  CHECK ((reversed_at IS NULL) = (reversal_reason IS NULL))
);
CREATE INDEX ix_payments_invoice ON payments (invoice_id);
CREATE INDEX ix_payments_banktx ON payments (bank_transaction_id);

CREATE TABLE ledger_entries (
  id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  contract_id         uuid NOT NULL REFERENCES contracts(id),
  bucket              text NOT NULL CHECK (bucket IN ('CREDIT','DEPOSIT')),
  reason              text NOT NULL,
  amount              bigint NOT NULL,
  invoice_id          uuid REFERENCES invoices(id),
  payment_id          uuid REFERENCES payments(id),
  bank_transaction_id uuid REFERENCES bank_transactions(id),
  occurred_on         date NOT NULL,
  note                text,
  created_by          uuid REFERENCES users(id),
  created_at          timestamptz NOT NULL DEFAULT now(),
  CHECK (
    (bucket = 'CREDIT'  AND amount > 0 AND reason IN ('OVERPAID','RENT_REFUND','CREDIT_RESTORED')) OR
    (bucket = 'CREDIT'  AND amount < 0 AND reason IN ('OVERPAID_REVERSED','CREDIT_APPLIED','CREDIT_REFUNDED')) OR
    (bucket = 'DEPOSIT' AND amount > 0 AND reason IN ('DEPOSIT_RECEIVED','DEPOSIT_COMPENSATION')) OR
    (bucket = 'DEPOSIT' AND amount < 0 AND reason IN ('DEPOSIT_REVERSED','DEPOSIT_APPLIED','DEPOSIT_FORFEITED','DEPOSIT_REFUNDED'))
  )
);
CREATE INDEX ix_ledger_contract ON ledger_entries (contract_id, bucket);

CREATE TABLE notifications (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  dedupe_key      text NOT NULL UNIQUE,
  kind            text NOT NULL CHECK (kind IN ('TENANT_INVITE','PASSWORD_RESET','INVOICE_ISSUED','PAYMENT_RECEIVED',
                                                'DUE_SOON','OVERDUE_1','OVERDUE_4','OVERDUE_7','CONTRACT_CANCELLED')),
  invoice_id      uuid REFERENCES invoices(id),
  recipient_email text NOT NULL,
  payload         jsonb NOT NULL,
  status          text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','SENT','FAILED')),
  attempts        smallint NOT NULL DEFAULT 0,
  next_attempt_at timestamptz NOT NULL DEFAULT now(),
  sent_at         timestamptz,
  last_error      text,
  created_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_notifications_due ON notifications (next_attempt_at) WHERE status = 'PENDING';

CREATE TABLE utility_bills (
  id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  service_id uuid NOT NULL REFERENCES services(id),
  period     text NOT NULL CHECK (period ~ '^[0-9]{4}-(0[1-9]|1[0-2])$'),
  amount     bigint NOT NULL CHECK (amount >= 0),
  note       text,
  created_at timestamptz NOT NULL DEFAULT now(),
  UNIQUE (service_id, period)
);

CREATE TABLE audit_logs (
  id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  owner_id    uuid REFERENCES users(id),
  actor_type  text NOT NULL CHECK (actor_type IN ('USER','SYSTEM','SEPAY')),
  actor_id    uuid,
  entity_type text NOT NULL,
  entity_id   uuid NOT NULL,
  action      text NOT NULL,
  before_data jsonb,
  after_data  jsonb,
  trace_id    text,
  created_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_audit_entity ON audit_logs (entity_type, entity_id, created_at DESC);

-- Sổ cái và nhật ký chỉ cho thêm dòng
CREATE FUNCTION forbid_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  RAISE EXCEPTION 'APPEND_ONLY: %', TG_TABLE_NAME;
END $$;
CREATE TRIGGER trg_ledger_append_only BEFORE UPDATE OR DELETE ON ledger_entries
  FOR EACH ROW EXECUTE FUNCTION forbid_change();
CREATE TRIGGER trg_audit_append_only BEFORE UPDATE OR DELETE ON audit_logs
  FOR EACH ROW EXECUTE FUNCTION forbid_change();

-- Dòng hóa đơn chỉ sửa được khi hóa đơn còn là bản nháp
CREATE FUNCTION forbid_issued_line_change() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE s text;
BEGIN
  SELECT status INTO s FROM invoices
   WHERE id = CASE WHEN TG_OP = 'DELETE' THEN OLD.invoice_id ELSE NEW.invoice_id END;
  IF s IS NOT NULL AND s <> 'DRAFT' THEN
    RAISE EXCEPTION 'INVOICE_NOT_DRAFT';
  END IF;
  RETURN CASE WHEN TG_OP = 'DELETE' THEN OLD ELSE NEW END;
END $$;
CREATE TRIGGER trg_lines_only_draft BEFORE INSERT OR UPDATE OR DELETE ON invoice_lines
  FOR EACH ROW EXECUTE FUNCTION forbid_issued_line_change();
