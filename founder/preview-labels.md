# Podium Air Android preview labels

Android 2.4.7 (39) and later read `celebration.preview_label` from row 1 of
`public.podium_founders_27`. The label is off by default. Old cached rows
without this key also start with the label off.

Only the targeted version code displays a label. The start and end are UTC
Unix milliseconds. With no `ends_ms`, the end is exactly 168 hours after
`starts_ms`. The end is exclusive. Reinstalling or refreshing never restarts
the clock. The app checks the cloud every two minutes while running. Offline
devices use the last valid configuration and their device clock. A device must
connect at least once to learn a new schedule or a change.

The separate top-level `preview` column controls early access to the gold
record. Keep it and the campaign dates unchanged when scheduling a label.
The schedule has no effect on signing, update detection or earned records.
Story exports always omit the label.

## Start a seven-day window

Run this in the PodiumAir Supabase SQL editor after replacing the NULL target
with the intended Android version code. As written it updates zero rows.
Running it again with a version code starts a new window.

```sql
with target as (select null::integer as version_code)
update public.podium_founders_27 as c
set celebration = jsonb_set(c.celebration, '{preview_label}',
  jsonb_build_object('enabled', true, 'version_code', target.version_code,
    'starts_ms', floor(extract(epoch from now()) * 1000)::bigint))
from target
where c.id = 1 and target.version_code > 0
returning c.celebration->'preview_label';
```

## End early or extend

To end early, set the nested `enabled` flag to false. To extend a window,
set its optional `ends_ms` to an absolute time after its start. Keep the
original start value. Each example targets only the specified version code
and does nothing until its NULL placeholder is replaced.

```sql
update public.podium_founders_27
set celebration = jsonb_set(celebration, '{preview_label,enabled}', 'false')
where id = 1 and (celebration #>> '{preview_label,version_code}')::integer = null::integer
returning celebration->'preview_label';
```

```sql
with target as (select null::integer as version_code, null::bigint as ends_ms)
update public.podium_founders_27 as c
set celebration = jsonb_set(c.celebration, '{preview_label,ends_ms}', to_jsonb(target.ends_ms))
from target
where c.id = 1 and (c.celebration #>> '{preview_label,version_code}')::integer = target.version_code
  and target.ends_ms > (c.celebration #>> '{preview_label,starts_ms}')::bigint
returning c.celebration->'preview_label';
```
