-- One public, read-only policy per client schema. No account data or secrets.
create table public.podium_live_config (
  id smallint primary key default 1 check (id = 1),
  prefetch_tracks smallint not null default 2 check (prefetch_tracks between 0 and 2),
  automatic_quality_search boolean not null default true,
  liquid_glass_allowed boolean not null default true,
  announcement text not null default '' check (
    char_length(announcement) <= 320 and announcement !~ '[[:cntrl:]]'
  )
);
alter table public.podium_live_config enable row level security;
revoke all on public.podium_live_config from public, anon, authenticated;
grant select on public.podium_live_config to anon, authenticated;
create policy read_live_config on public.podium_live_config
  for select to anon, authenticated using (id = 1);
insert into public.podium_live_config default values;
