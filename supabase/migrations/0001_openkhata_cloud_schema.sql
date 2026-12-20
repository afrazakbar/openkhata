-- =============================================================================
-- OpenKhata Cloud Schema & Row Level Security (RLS)
-- Migration: 0001_openkhata_cloud_schema.sql
-- Target: Supabase PostgreSQL (Project ref: rmxdvbdfhmtnvjqwpgzi)
--
-- IMPORTANT: Run this script in your Supabase Dashboard -> SQL Editor.
-- It is idempotent (CREATE TABLE IF NOT EXISTS) and will NOT drop existing data.
-- =============================================================================

create extension if not exists "pgcrypto";

-- -----------------------------------------------------------------------------
-- 1. PROFILES (mirrors auth.users)
-- -----------------------------------------------------------------------------
create table if not exists public.profiles (
    id uuid primary key references auth.users(id) on delete cascade,
    full_name text not null default '',
    email text not null default '',
    phone text not null default '',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create or replace function public.handle_new_auth_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    insert into public.profiles (id, full_name, email)
    values (
        new.id,
        coalesce(new.raw_user_meta_data ->> 'full_name', ''),
        coalesce(new.email, '')
    )
    on conflict (id) do update
    set full_name = excluded.full_name,
        email = excluded.email,
        updated_at = now();
    return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
    after insert on auth.users
    for each row execute function public.handle_new_auth_user();

-- -----------------------------------------------------------------------------
-- 2. BUSINESSES & MEMBERSHIPS
-- -----------------------------------------------------------------------------
create table if not exists public.businesses (
    id uuid primary key default gen_random_uuid(),
    name text not null check (length(trim(name)) > 0),
    owner_name text not null default '',
    tagline text not null default 'Your business. Your books. Your control.',
    gstin text not null default '',
    pan text not null default '',
    is_gst_enabled boolean not null default true,
    state_code text not null default '29',
    address text not null default '',
    phone text not null default '',
    email text not null default '',
    bank_name text not null default '',
    bank_account_no text not null default '',
    bank_ifsc text not null default '',
    upi_id text not null default '',
    currency_code text not null default 'INR',
    currency_symbol text not null default '₹',
    financial_year_label text not null default '2627',
    invoice_terms text not null default 'Thank you for your business. Subject to local jurisdiction.',
    authorized_signatory text not null default '',
    allow_negative_stock boolean not null default false,
    auto_round_off boolean not null default true,
    indian_number_grouping boolean not null default true,
    created_by uuid references auth.users(id),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create table if not exists public.business_members (
    id uuid primary key default gen_random_uuid(),
    business_id uuid not null references public.businesses(id) on delete cascade,
    user_id uuid not null references auth.users(id) on delete cascade,
    role text not null default 'owner'
        check (role in ('owner', 'admin', 'accountant', 'cashier', 'inventory', 'sales', 'auditor')),
    created_at timestamptz not null default now(),
    unique (business_id, user_id)
);

create index if not exists idx_business_members_user on public.business_members(user_id);
create index if not exists idx_business_members_business on public.business_members(business_id);

-- -----------------------------------------------------------------------------
-- 3. SECURITY DEFINER AUTHORIZATION HELPERS (fixed search_path)
-- -----------------------------------------------------------------------------
create or replace function public.is_business_member(bid uuid)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
    select exists (
        select 1 from public.business_members bm
        where bm.business_id = bid and bm.user_id = auth.uid()
    );
$$;

create or replace function public.can_write_business(bid uuid)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
    select exists (
        select 1 from public.business_members bm
        where bm.business_id = bid
          and bm.user_id = auth.uid()
          and bm.role in ('owner', 'admin', 'accountant', 'cashier', 'inventory', 'sales')
    );
$$;

create or replace function public.is_business_admin(bid uuid)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
    select exists (
        select 1 from public.business_members bm
        where bm.business_id = bid
          and bm.user_id = auth.uid()
          and bm.role in ('owner', 'admin')
    );
$$;

-- -----------------------------------------------------------------------------
-- 4. BUSINESS DATA TABLES (strictly isolated by business_id)
-- -----------------------------------------------------------------------------
create table if not exists public.accounts (
    id uuid primary key default gen_random_uuid(),
    business_id uuid not null references public.businesses(id) on delete cascade,
    code text not null,
    name text not null,
    type text not null check (type in ('ASSET', 'LIABILITY', 'EQUITY', 'INCOME', 'EXPENSE')),
    is_system boolean not null default true,
    opening_balance_paise bigint not null default 0,
    unique (business_id, code)
);
create index if not exists idx_accounts_business on public.accounts(business_id);

create table if not exists public.number_sequences (
    id uuid primary key default gen_random_uuid(),
    business_id uuid not null references public.businesses(id) on delete cascade,
    doc_type text not null,
    fy_label text not null,
    prefix text not null,
    next_number integer not null default 1,
    unique (business_id, doc_type, fy_label)
);

create table if not exists public.parties (
    id bigint generated always as identity primary key,
    business_id uuid not null references public.businesses(id) on delete cascade,
    name text not null,
    role text not null default 'CUSTOMER' check (role in ('CUSTOMER', 'SUPPLIER', 'BOTH')),
    phone text not null default '',
    email text not null default '',
    gstin text not null default '',
    state_code text not null default '29',
    billing_address text not null default '',
    shipping_address text not null default '',
    payment_terms_days integer not null default 15,
    credit_limit_paise bigint not null default 0,
    opening_balance_paise bigint not null default 0,
    tags text not null default '',
    notes text not null default '',
    is_archived boolean not null default false,
    created_at_millis bigint not null default (extract(epoch from now()) * 1000)::bigint
);
create index if not exists idx_parties_business on public.parties(business_id);

create table if not exists public.products (
    id bigint generated always as identity primary key,
    business_id uuid not null references public.businesses(id) on delete cascade,
    name text not null,
    description text not null default '',
    sku text not null default '',
    barcode text not null default '',
    hsn_sac text not null default '',
    category text not null default 'General',
    brand text not null default '',
    unit text not null default 'PCS',
    purchase_price_paise bigint not null default 0,
    sales_price_paise bigint not null default 0,
    mrp_paise bigint not null default 0,
    tax_rate_bps integer not null default 1800,
    cess_rate_bps integer not null default 0,
    tax_inclusive boolean not null default false,
    is_service boolean not null default false,
    current_stock_milli bigint not null default 0,
    avg_cost_paise bigint not null default 0,
    reorder_threshold_milli bigint not null default 5000,
    batch_number text not null default '',
    expiry_date_millis bigint,
    is_archived boolean not null default false,
    created_at_millis bigint not null default (extract(epoch from now()) * 1000)::bigint
);
create index if not exists idx_products_business on public.products(business_id);
create index if not exists idx_products_barcode on public.products(business_id, barcode);

create table if not exists public.documents (
    id bigint generated always as identity primary key,
    business_id uuid not null references public.businesses(id) on delete cascade,
    doc_number text not null,
    doc_type text not null,
    status text not null,
    doc_date_millis bigint not null,
    due_date_millis bigint,
    party_id bigint references public.parties(id) on delete set null,
    party_name text not null default 'Walk-in Customer',
    party_gstin text not null default '',
    party_state_code text not null default '',
    tax_treatment text not null default 'INTRA_STATE',
    source_doc_id bigint references public.documents(id) on delete set null,
    idempotency_key text not null,
    is_pos_sale boolean not null default false,
    gross_subtotal_paise bigint not null default 0,
    item_discount_paise bigint not null default 0,
    doc_discount_type text not null default 'FIXED',
    doc_discount_value bigint not null default 0,
    doc_discount_paise bigint not null default 0,
    taxable_total_paise bigint not null default 0,
    cgst_total_paise bigint not null default 0,
    sgst_total_paise bigint not null default 0,
    igst_total_paise bigint not null default 0,
    cess_total_paise bigint not null default 0,
    total_tax_paise bigint not null default 0,
    shipping_paise bigint not null default 0,
    round_off_paise bigint not null default 0,
    grand_total_paise bigint not null default 0,
    paid_amount_paise bigint not null default 0,
    currency_code text not null default 'INR',
    notes text not null default '',
    terms text not null default '',
    created_at_millis bigint not null default (extract(epoch from now()) * 1000)::bigint,
    unique (business_id, doc_number),
    unique (business_id, idempotency_key)
);
create index if not exists idx_documents_business on public.documents(business_id);
create index if not exists idx_documents_party on public.documents(party_id);

create table if not exists public.document_lines (
    id bigint generated always as identity primary key,
    business_id uuid not null references public.businesses(id) on delete cascade,
    document_id bigint not null references public.documents(id) on delete cascade,
    product_id bigint references public.products(id) on delete set null,
    description text not null,
    hsn_sac text not null default '',
    unit text not null default 'PCS',
    qty_milli bigint not null,
    unit_price_paise bigint not null,
    unit_cost_snapshot_paise bigint not null default 0,
    discount_type text not null default 'PERCENT',
    discount_value bigint not null default 0,
    tax_rate_bps integer not null default 0,
    cess_rate_bps integer not null default 0,
    tax_inclusive boolean not null default false,
    is_service boolean not null default false,
    gross_amount_paise bigint not null default 0,
    item_discount_paise bigint not null default 0,
    doc_discount_share_paise bigint not null default 0,
    taxable_paise bigint not null default 0,
    cgst_paise bigint not null default 0,
    sgst_paise bigint not null default 0,
    igst_paise bigint not null default 0,
    cess_paise bigint not null default 0,
    line_total_paise bigint not null default 0
);
create index if not exists idx_doc_lines_doc on public.document_lines(document_id);
create index if not exists idx_doc_lines_business on public.document_lines(business_id);

create table if not exists public.payments (
    id bigint generated always as identity primary key,
    business_id uuid not null references public.businesses(id) on delete cascade,
    receipt_number text not null,
    direction text not null check (direction in ('RECEIVED', 'MADE', 'REFUND')),
    party_id bigint references public.parties(id) on delete set null,
    party_name text not null default 'Walk-in Customer',
    method text not null default 'CASH',
    account_code text not null default '1000',
    amount_paise bigint not null check (amount_paise > 0),
    unallocated_paise bigint not null default 0,
    reference text not null default '',
    date_millis bigint not null,
    notes text not null default '',
    idempotency_key text not null,
    unique (business_id, idempotency_key)
);
create index if not exists idx_payments_business on public.payments(business_id);

create table if not exists public.payment_allocations (
    id bigint generated always as identity primary key,
    business_id uuid not null references public.businesses(id) on delete cascade,
    payment_id bigint not null references public.payments(id) on delete cascade,
    document_id bigint not null references public.documents(id) on delete cascade,
    allocated_paise bigint not null check (allocated_paise > 0)
);
create index if not exists idx_pay_alloc_business on public.payment_allocations(business_id);

create table if not exists public.inventory_movements (
    id bigint generated always as identity primary key,
    business_id uuid not null references public.businesses(id) on delete cascade,
    product_id bigint not null references public.products(id) on delete cascade,
    product_name text not null,
    movement_type text not null,
    qty_delta_milli bigint not null,
    unit_cost_paise bigint not null default 0,
    reference_doc_id bigint references public.documents(id) on delete set null,
    reference_label text not null default '',
    notes text not null default '',
    date_millis bigint not null,
    idempotency_key text not null,
    unique (business_id, idempotency_key)
);
create index if not exists idx_inv_mov_business on public.inventory_movements(business_id);

create table if not exists public.journal_entries (
    id bigint generated always as identity primary key,
    business_id uuid not null references public.businesses(id) on delete cascade,
    entry_number text not null,
    date_millis bigint not null,
    reference_type text not null,
    reference_id bigint,
    description text not null,
    idempotency_key text not null,
    reversed_by_entry_id bigint references public.journal_entries(id) on delete set null,
    total_debit_paise bigint not null check (total_debit_paise > 0),
    total_credit_paise bigint not null check (total_credit_paise = total_debit_paise),
    unique (business_id, entry_number),
    unique (business_id, idempotency_key)
);
create index if not exists idx_journal_entries_business on public.journal_entries(business_id);

create table if not exists public.journal_lines (
    id bigint generated always as identity primary key,
    business_id uuid not null references public.businesses(id) on delete cascade,
    entry_id bigint not null references public.journal_entries(id) on delete cascade,
    account_code text not null,
    account_name text not null,
    debit_paise bigint not null default 0 check (debit_paise >= 0),
    credit_paise bigint not null default 0 check (credit_paise >= 0),
    party_id bigint references public.parties(id) on delete set null
);
create index if not exists idx_journal_lines_entry on public.journal_lines(entry_id);
create index if not exists idx_journal_lines_business on public.journal_lines(business_id);

create table if not exists public.expenses (
    id bigint generated always as identity primary key,
    business_id uuid not null references public.businesses(id) on delete cascade,
    expense_number text not null,
    category text not null,
    expense_account_code text not null,
    description text not null,
    party_id bigint references public.parties(id) on delete set null,
    party_name text not null default '',
    base_amount_paise bigint not null check (base_amount_paise > 0),
    tax_paise bigint not null default 0,
    total_amount_paise bigint not null,
    payment_method text not null default 'CASH',
    paid_account_code text not null default '1000',
    reference text not null default '',
    date_millis bigint not null,
    notes text not null default '',
    idempotency_key text not null,
    unique (business_id, idempotency_key)
);
create index if not exists idx_expenses_business on public.expenses(business_id);

create table if not exists public.cash_drawer_sessions (
    id bigint generated always as identity primary key,
    business_id uuid not null references public.businesses(id) on delete cascade,
    cashier_name text not null default 'Owner',
    opened_at_millis bigint not null,
    closed_at_millis bigint,
    opening_cash_paise bigint not null default 0,
    closing_cash_paise bigint,
    status text not null default 'OPEN' check (status in ('OPEN', 'CLOSED')),
    notes text not null default ''
);
create index if not exists idx_drawer_business on public.cash_drawer_sessions(business_id);

create table if not exists public.audit_logs (
    id bigint generated always as identity primary key,
    business_id uuid not null references public.businesses(id) on delete cascade,
    actor_user_id uuid default auth.uid(),
    action text not null,
    entity_type text not null,
    entity_id bigint,
    summary text not null,
    timestamp_millis bigint not null default (extract(epoch from now()) * 1000)::bigint
);
create index if not exists idx_audit_business on public.audit_logs(business_id);

-- -----------------------------------------------------------------------------
-- 5. ATOMIC SECURE RPC FUNCTIONS
-- -----------------------------------------------------------------------------
create or replace function public.create_business_with_owner(
    p_name text,
    p_owner_name text,
    p_phone text,
    p_email text,
    p_address text,
    p_state_code text,
    p_is_gst_enabled boolean,
    p_gstin text,
    p_pan text,
    p_upi_id text,
    p_currency_code text,
    p_currency_symbol text,
    p_fy_label text
)
returns public.businesses
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
    v_business public.businesses;
begin
    if v_uid is null then
        raise exception 'Authentication required';
    end if;
    if length(trim(coalesce(p_name, ''))) = 0 then
        raise exception 'Business name is required';
    end if;

    -- Prevent duplicate onboarding if user already owns a business
    select b.* into v_business
    from public.businesses b
    join public.business_members bm on bm.business_id = b.id
    where bm.user_id = v_uid
    order by bm.created_at asc
    limit 1;

    if found then
        return v_business;
    end if;

    insert into public.businesses (
        name, owner_name, phone, email, address, state_code,
        is_gst_enabled, gstin, pan, upi_id, currency_code, currency_symbol,
        financial_year_label, created_by
    ) values (
        trim(p_name),
        trim(coalesce(p_owner_name, '')),
        trim(coalesce(p_phone, '')),
        trim(coalesce(p_email, '')),
        trim(coalesce(p_address, '')),
        coalesce(nullif(trim(p_state_code), ''), '29'),
        coalesce(p_is_gst_enabled, true),
        upper(trim(coalesce(p_gstin, ''))),
        upper(trim(coalesce(p_pan, ''))),
        trim(coalesce(p_upi_id, '')),
        coalesce(nullif(trim(p_currency_code), ''), 'INR'),
        coalesce(nullif(trim(p_currency_symbol), ''), '₹'),
        coalesce(nullif(trim(p_fy_label), ''), '2627'),
        v_uid
    )
    returning * into v_business;

    insert into public.business_members (business_id, user_id, role)
    values (v_business.id, v_uid, 'owner');

    -- Seed default Chart of Accounts for this business
    insert into public.accounts (business_id, code, name, type, is_system) values
        (v_business.id, '1000', 'Cash in Hand', 'ASSET', true),
        (v_business.id, '1010', 'Bank Account', 'ASSET', true),
        (v_business.id, '1100', 'Accounts Receivable', 'ASSET', true),
        (v_business.id, '1200', 'Inventory Asset', 'ASSET', true),
        (v_business.id, '1300', 'GST Input Tax Credit', 'ASSET', true),
        (v_business.id, '2000', 'Accounts Payable', 'LIABILITY', true),
        (v_business.id, '2110', 'CGST Output Payable', 'LIABILITY', true),
        (v_business.id, '2120', 'SGST Output Payable', 'LIABILITY', true),
        (v_business.id, '2130', 'IGST Output Payable', 'LIABILITY', true),
        (v_business.id, '2140', 'GST Cess Payable', 'LIABILITY', true),
        (v_business.id, '3000', 'Owner''s Equity / Capital', 'EQUITY', true),
        (v_business.id, '4000', 'Sales Revenue', 'INCOME', true),
        (v_business.id, '4010', 'Shipping & Other Charges', 'INCOME', true),
        (v_business.id, '4100', 'Sales Returns & Allowances', 'INCOME', true),
        (v_business.id, '5000', 'Cost of Goods Sold', 'EXPENSE', true),
        (v_business.id, '5100', 'Purchases (Non-Stock)', 'EXPENSE', true),
        (v_business.id, '5200', 'Rent', 'EXPENSE', true),
        (v_business.id, '5210', 'Utilities & Internet', 'EXPENSE', true),
        (v_business.id, '5220', 'Salaries & Wages', 'EXPENSE', true),
        (v_business.id, '5230', 'Travel & Conveyance', 'EXPENSE', true),
        (v_business.id, '5240', 'Freight & Transport', 'EXPENSE', true),
        (v_business.id, '5250', 'Office & Misc Expenses', 'EXPENSE', true),
        (v_business.id, '5260', 'Rounding & Stock Adjustment', 'EXPENSE', true)
    on conflict (business_id, code) do nothing;

    insert into public.audit_logs (business_id, actor_user_id, action, entity_type, summary)
    values (v_business.id, v_uid, 'ORG_SETUP', 'BUSINESS', 'Created business ' || v_business.name);

    return v_business;
end;
$$;

create or replace function public.next_document_number(
    p_business_id uuid,
    p_doc_type text,
    p_fy_label text,
    p_default_prefix text
)
returns text
language plpgsql
security definer
set search_path = public
as $$
declare
    v_seq integer;
    v_prefix text;
begin
    if not public.can_write_business(p_business_id) then
        raise exception 'Not authorized to allocate numbers for this business';
    end if;

    insert into public.number_sequences (business_id, doc_type, fy_label, prefix, next_number)
    values (p_business_id, p_doc_type, p_fy_label, p_default_prefix, 1)
    on conflict (business_id, doc_type, fy_label) do nothing;

    update public.number_sequences
    set next_number = next_number + 1
    where business_id = p_business_id
      and doc_type = p_doc_type
      and fy_label = p_fy_label
    returning prefix, next_number - 1 into v_prefix, v_seq;

    return v_prefix || '-' || p_fy_label || '-' || lpad(v_seq::text, 4, '0');
end;
$$;

-- -----------------------------------------------------------------------------
-- 6. ROW LEVEL SECURITY (RLS) ON EVERY TABLE
-- -----------------------------------------------------------------------------
alter table public.profiles enable row level security;
alter table public.businesses enable row level security;
alter table public.business_members enable row level security;
alter table public.accounts enable row level security;
alter table public.number_sequences enable row level security;
alter table public.parties enable row level security;
alter table public.products enable row level security;
alter table public.documents enable row level security;
alter table public.document_lines enable row level security;
alter table public.payments enable row level security;
alter table public.payment_allocations enable row level security;
alter table public.inventory_movements enable row level security;
alter table public.journal_entries enable row level security;
alter table public.journal_lines enable row level security;
alter table public.expenses enable row level security;
alter table public.cash_drawer_sessions enable row level security;
alter table public.audit_logs enable row level security;

-- Profiles: users only view/update their own profile
drop policy if exists profiles_select_own on public.profiles;
create policy profiles_select_own on public.profiles for select using (id = auth.uid());
drop policy if exists profiles_update_own on public.profiles;
create policy profiles_update_own on public.profiles for update using (id = auth.uid()) with check (id = auth.uid());

-- Businesses: members can read, admins can update, creation goes through create_business_with_owner RPC
drop policy if exists businesses_select_member on public.businesses;
create policy businesses_select_member on public.businesses for select using (public.is_business_member(id));
drop policy if exists businesses_update_admin on public.businesses;
create policy businesses_update_admin on public.businesses for update using (public.is_business_admin(id)) with check (public.is_business_admin(id));

-- Business Members: members can read own business team; only admins manage members (prevents self-escalation!)
drop policy if exists members_select_team on public.business_members;
create policy members_select_team on public.business_members for select using (public.is_business_member(business_id));
drop policy if exists members_insert_admin on public.business_members;
create policy members_insert_admin on public.business_members for insert with check (public.is_business_admin(business_id));
drop policy if exists members_update_admin on public.business_members;
create policy members_update_admin on public.business_members for update
    using (public.is_business_admin(business_id))
    with check (public.is_business_admin(business_id));
drop policy if exists members_delete_admin on public.business_members;
create policy members_delete_admin on public.business_members for delete using (public.is_business_admin(business_id));

-- Helper macro via DO block to apply strict tenant-isolation policies to every business_id table
do $$
declare
    tbl text;
    tables text[] := array[
        'accounts', 'number_sequences', 'parties', 'products', 'documents',
        'document_lines', 'payments', 'payment_allocations',
        'inventory_movements', 'journal_entries', 'journal_lines',
        'expenses', 'cash_drawer_sessions', 'audit_logs'
    ];
begin
    foreach tbl in array tables loop
        execute format('drop policy if exists %I_select on public.%I', tbl, tbl);
        execute format('create policy %I_select on public.%I for select using (public.is_business_member(business_id))', tbl, tbl);

        execute format('drop policy if exists %I_insert on public.%I', tbl, tbl);
        execute format('create policy %I_insert on public.%I for insert with check (public.can_write_business(business_id))', tbl, tbl);

        execute format('drop policy if exists %I_update on public.%I', tbl, tbl);
        execute format('create policy %I_update on public.%I for update using (public.can_write_business(business_id)) with check (public.can_write_business(business_id))', tbl, tbl);

        execute format('drop policy if exists %I_delete on public.%I', tbl, tbl);
        execute format('create policy %I_delete on public.%I for delete using (public.is_business_admin(business_id))', tbl, tbl);
    end loop;
end $$;

-- Grant RPC execution strictly to authenticated users
revoke all on function public.create_business_with_owner from public;
grant execute on function public.create_business_with_owner to authenticated;
revoke all on function public.next_document_number from public;
grant execute on function public.next_document_number to authenticated;
