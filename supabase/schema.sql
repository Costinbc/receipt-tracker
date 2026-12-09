-- ReceiptTracker remote tier. Run once in the Supabase SQL editor of a new project.
-- The app reaches this table through PostgREST at <project>/rest/v1/expenses.

create table if not exists public.expenses (
    -- Generated on the phone, so offline-created rows already have their final key.
    id          uuid primary key,
    merchant    text        not null,
    -- Minor units (bani, cents), never floating point.
    total_minor bigint      not null check (total_minor > 0),
    currency    char(3)     not null,
    date        date        not null,
    category    text        not null,
    note        text        not null default '',
    -- Tombstone: deletes must sync too.
    deleted     boolean     not null default false,
    updated_at  timestamptz not null default now()
);

-- "What changed since X" is the only query the sync worker runs.
create index if not exists expenses_updated_at_idx on public.expenses (updated_at);

-- The server owns updated_at, so ordering never depends on a phone's clock.
create or replace function public.touch_updated_at() returns trigger
language plpgsql as $$
begin
    new.updated_at := now();
    return new;
end;
$$;

drop trigger if exists expenses_touch_updated_at on public.expenses;
create trigger expenses_touch_updated_at
    before insert or update on public.expenses
    for each row execute function public.touch_updated_at();

-- Table privileges for the role the app's key maps to. RLS policies only filter rows; a role also
-- needs the plain privilege on the table, and new Supabase projects do not grant it to anon
-- automatically. Without this every request fails with 401 "permission denied for table expenses".
-- No DELETE: deletes are tombstone updates.
grant select, insert, update on public.expenses to anon;

-- Without RLS the anon key that ships in the APK could do anything to the table.
alter table public.expenses enable row level security;

-- Prototype policy: there are no user accounts yet, so the anon role may read and write rows,
-- but never hard-delete them (deleting is a tombstone update). Per-user rows need Supabase Auth
-- and an owner column; that is future work.
drop policy if exists "anon read" on public.expenses;
create policy "anon read" on public.expenses for select to anon using (true);

drop policy if exists "anon insert" on public.expenses;
create policy "anon insert" on public.expenses for insert to anon with check (true);

drop policy if exists "anon update" on public.expenses;
create policy "anon update" on public.expenses for update to anon using (true) with check (true);
