-- Only a listener's Supabase session can read or change that listener's files.
create table public.podium_sync_files (
    owner_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    name text not null check (name ~ '^(device-[0-9a-f-]{36}|replay-[0-9a-f-]{36}-[0-9]{4}-(0[1-9]|1[0-2]))\.json\.gz$'),
    payload text not null check (octet_length(payload) between 4 and 5592408),
    size_bytes int generated always as (octet_length(decode(payload,'base64'))) stored,
    digest text generated always as (encode(sha256(decode(payload,'base64')),'hex')) stored,
    modified_at timestamptz not null default clock_timestamp(),
    primary key(owner_id, name)
);
alter table public.podium_sync_files enable row level security;
revoke all on public.podium_sync_files from public, anon, authenticated;
grant select, delete, insert(name,payload), update(name,payload) on public.podium_sync_files to authenticated;
create policy own_files on public.podium_sync_files for all to authenticated
    using ((select auth.uid()) = owner_id) with check ((select auth.uid()) = owner_id);

create schema if not exists podium_private;
revoke all on schema podium_private from public, anon, authenticated;
create function podium_private.limit_files() returns trigger
language plpgsql security invoker set search_path = '' as $$
declare used_bytes bigint; n int;
begin
    perform pg_advisory_xact_lock(hashtextextended(new.owner_id::text, 0));
    select coalesce(sum(size_bytes),0), count(*) into used_bytes, n
      from public.podium_sync_files where owner_id=new.owner_id and name<>new.name;
    if used_bytes + octet_length(decode(new.payload,'base64')) > 20971520 or n >= 512 then
        raise exception 'Backup limit reached' using errcode='P0001';
    end if;
    new.modified_at := clock_timestamp();
    return new;
end $$;
create trigger limit_files before insert or update on public.podium_sync_files
    for each row execute function podium_private.limit_files();

-- Only the registration function can spend sign-up slots. No raw IPs are kept.
grant usage on schema podium_private to service_role;
create table podium_private.registration_limits (
    bucket timestamptz not null,
    source text not null,
    hits int not null,
    primary key (bucket, source)
);
grant select,insert,update,delete on podium_private.registration_limits to service_role;
create function public.podium_registration_slot(source_hash text) returns boolean
language plpgsql security invoker set search_path = '' as $$
declare h timestamptz := date_trunc('hour', now()); n int;
begin
    delete from podium_private.registration_limits where bucket < h;
    insert into podium_private.registration_limits as l values(h,source_hash,1)
        on conflict (bucket,source) do update set hits=l.hits+1 returning hits into n;
    if n > 6 then return false; end if;
    insert into podium_private.registration_limits as l values(h,'all',1)
        on conflict (bucket,source) do update set hits=l.hits+1 returning hits into n;
    return n <= 100;
end $$;
revoke all on function public.podium_registration_slot(text) from public, anon, authenticated;
grant execute on function public.podium_registration_slot(text) to service_role;
