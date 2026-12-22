-- Keep the original row and its existing values for production and v1 readers.
alter table public.podium_live_config
  add column encore_enabled boolean not null default true,
  drop constraint podium_live_config_id_check,
  add constraint podium_live_config_channel_check check (id in (1,2));
alter policy read_live_config on public.podium_live_config
  using (id in (1,2));
comment on column public.podium_live_config.id is
  '1 = stable, 2 = development. Neither channel may contain private data.';
insert into public.podium_live_config (id, encore_enabled) values (2, false);
