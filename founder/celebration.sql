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
 set celebration=$program${
  "greeting": "Happy New Year",
  "signature": "by Prem",
  "tap_hint": "Tap me!",
  "preview_home": true,
  "fireworks": true,
  "playlist_enabled": true,
  "stories_enabled": true,
  "playlist_title": "December to Forever",
  "tracks": [
    {
      "title": "End of Beginning",
      "artist": "Djo"
    },
    {
      "title": "Happy New Year",
      "artist": "ABBA"
    },
    {
      "title": "Last Christmas",
      "artist": "Wham!"
    },
    {
      "title": "Christmas Lights",
      "artist": "Coldplay"
    },
    {
      "title": "Snowman",
      "artist": "Sia"
    },
    {
      "title": "Christmas Time Is Here",
      "artist": "Vince Guaraldi Trio"
    },
    {
      "title": "Let It Snow! Let It Snow! Let It Snow!",
      "artist": "Dean Martin"
    },
    {
      "title": "It’s Beginning to Look a Lot Like Christmas",
      "artist": "Michael Bublé"
    },
    {
      "title": "Christmas in Harlem",
      "artist": "Kanye West"
    },
    {
      "title": "Wonderful Christmastime",
      "artist": "Paul McCartney"
    },
    {
      "title": "White Winter Hymnal",
      "artist": "Fleet Foxes"
    },
    {
      "title": "New Year’s Day",
      "artist": "Taylor Swift"
    },
    {
      "title": "My Kind of Woman",
      "artist": "Mac DeMarco"
    },
    {
      "title": "Pink + White",
      "artist": "Frank Ocean"
    },
    {
      "title": "911 / Mr. Lonely",
      "artist": "Tyler, the Creator"
    },
    {
      "title": "Everything in Its Right Place",
      "artist": "Radiohead"
    },
    {
      "title": "Rapp Snitch Knishes",
      "artist": "MF DOOM"
    },
    {
      "title": "Good Life",
      "artist": "Kanye West"
    },
    {
      "title": "Midnight City",
      "artist": "M83"
    },
    {
      "title": "One More Time",
      "artist": "Daft Punk"
    },
    {
      "title": "Auld Lang Syne",
      "artist": "Traditional"
    }
  ]
}$program$::jsonb
 where id=1 and celebration='{}'::jsonb;
notify pgrst, 'reload schema';