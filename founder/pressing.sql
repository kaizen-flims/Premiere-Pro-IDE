-- Public-facing pressing codes belong to the same owner as the existing award.
-- No table-wide read, change, or delete privileges are added.
alter table public.podium_founder_unlocks
    add column edition_number text check (edition_number ~ '^[0-9]{12}$');
create unique index podium_founders_27_unique_numbers
    on public.podium_founder_unlocks (edition_number) where edition_number is not null;
grant select (edition_number), insert (edition_number) on public.podium_founder_unlocks to authenticated;
notify pgrst, 'reload schema';