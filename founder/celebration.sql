-- Public campaign metadata only. Older clients request an explicit projection.
alter table public.podium_founders_27
  add column celebration jsonb not null default '{}'::jsonb,
  add column instagram_app_id text,
  add constraint founder_campaign_shape check (
    jsonb_typeof(celebration)='object' and octet_length(celebration::text)<=24576
    and (not (celebration ? 'tracks') or (
      jsonb_typeof(celebration->'tracks')='array' and jsonb_array_length(celebration->'tracks') between 1 and 50
    ))
  ),
  add constraint founder_instagram_numeric check (instagram_app_id is null or instagram_app_id ~ '^[0-9]{5,24}$');
update public.podium_founders_27
set celebration = (celebration - 'tracks' - 'playlist_title') || jsonb_build_object('playlist_id', 'PLU0I09Udd19A', 'playlist_enabled', true)
where id = 1 and (celebration->>'playlist_id' is null or celebration->>'playlist_id' = 'PLU0I09Udd19A')
returning id,celebration,starts_ms,ends_ms;
notify pgrst, 'reload schema';
