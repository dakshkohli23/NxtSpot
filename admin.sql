-- 1. Admin list (only you can edit it, from the SQL Editor)
create table if not exists public.admins (user_id uuid primary key references auth.users on delete cascade);
alter table public.admins enable row level security;
drop policy if exists "see own" on public.admins;
create policy "see own" on public.admins for select using (auth.uid() = user_id);
revoke insert, update, delete on public.admins from anon, authenticated;
grant select on public.admins to authenticated;

-- 2. Places: everyone reads approved ones, only admins add
do $$ declare p record; begin
  for p in select policyname from pg_policies where schemaname = 'public' and tablename = 'places' loop
    execute format('drop policy %I on public.places', p.policyname);
  end loop;
end $$;
alter table public.places enable row level security;
create policy "read approved" on public.places for select using (status = 'approved');
create policy "admin adds" on public.places for insert to authenticated
  with check (exists (select 1 from public.admins a where a.user_id = auth.uid()));
revoke update, delete on public.places from anon, authenticated;
grant select on public.places to anon, authenticated;
grant insert on public.places to authenticated;

-- 3. Fix places you already entered (spelling, spaces, approval)
update public.places set city = initcap(trim(city)), status = 'approved'
  where lower(trim(city)) in ('ghaziabad', 'noida', 'delhi');

-- 4. Make yourself admin: put your app sign-in email here
insert into public.admins
  select id from auth.users where lower(email) = lower('YOUR_EMAIL')
  on conflict do nothing;

-- Check the result
select name, city, status, (select count(*) from public.admins) as admin_count from public.places;
