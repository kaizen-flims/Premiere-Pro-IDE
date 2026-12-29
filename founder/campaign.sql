-- Additive campaign data. No changes to playback, cloud backups or previous clients.
create table public.podium_founders_27 (
  id smallint primary key check (id = 1),
  enabled boolean not null default true,
  preview boolean not null default true,
  starts_ms bigint not null default 1798741800000,
  ends_ms bigint not null default 1799346600000,
  check (ends_ms > starts_ms),
  hint text not null default 'Something golden awaits. Try tapping the Podium Air logo on your homepage.' check (length(hint) between 1 and 130),
  hint_seconds smallint not null default 8 check (hint_seconds between 3 and 30),
  message text not null default 'You made a little app I built for myself part of your day. Thank you for listening.' check (length(message) between 1 and 170),
  accent text not null default 'EECB89' check (accent ~ '^[0-9A-Fa-f]{6}$'),
  dust smallint not null default 96 check (dust between 0 and 192),
  reveal_ms integer not null default 2150 check (reveal_ms between 900 and 4500),
  badge text not null default 'Founder ’27' check (length(badge) between 1 and 24),
  pressing smallint not null default 1 check (pressing in (1,2))
);
alter table public.podium_founders_27 enable row level security;
revoke all on public.podium_founders_27 from public, anon, authenticated;
grant select on public.podium_founders_27 to anon, authenticated;
create policy founders_campaign_read on public.podium_founders_27 for select to anon, authenticated using (true);
insert into public.podium_founders_27(id) values (1);

create table public.podium_founder_unlocks (
  user_id uuid primary key default auth.uid() references auth.users(id) on delete cascade,
  earned_ms bigint not null,
  saved_at timestamptz not null default now()
);
alter table public.podium_founder_unlocks enable row level security;
revoke all on public.podium_founder_unlocks from public, anon, authenticated;
grant select (earned_ms), insert (earned_ms) on public.podium_founder_unlocks to authenticated;
create policy founder_own_read on public.podium_founder_unlocks for select to authenticated
  using ((select auth.uid())=user_id);
-- A cosmetic earned offline can be synchronized on the next sign-in.
create policy founder_own_save on public.podium_founder_unlocks for insert to authenticated
  with check ((select auth.uid())=user_id and earned_ms <= extract(epoch from now()) * 1000 + 60000 and exists (
    select 1 from public.podium_founders_27 c where c.enabled and earned_ms >= c.starts_ms and earned_ms < c.ends_ms
  ));
notify pgrst, 'reload schema';