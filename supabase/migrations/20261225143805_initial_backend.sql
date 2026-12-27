-- Account-owned data is removed when the corresponding Auth user is deleted.
create table public.user_settings (
  user_id uuid primary key references auth.users(id) on delete cascade,
  settings jsonb not null default '{}'::jsonb,
  updated_at timestamptz not null default now()
);

create table public.watch_words (
  id bigint generated always as identity primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  word text not null,
  updated_at timestamptz not null default now()
);

create table public.shared_keywords (
  id bigint generated always as identity primary key,
  word text not null,
  language text not null,
  category text not null
);

create table public.feedback (
  id bigint generated always as identity primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  type text not null,
  note text not null,
  app_version text not null,
  created_at timestamptz not null default now()
);

alter table public.user_settings enable row level security;
alter table public.watch_words enable row level security;
alter table public.shared_keywords enable row level security;
alter table public.feedback enable row level security;

revoke all on public.user_settings, public.watch_words, public.shared_keywords, public.feedback from anon, authenticated;
grant select, insert, update, delete on public.user_settings, public.watch_words to authenticated;
grant select on public.shared_keywords to authenticated;
grant select, insert on public.feedback to authenticated;

create policy "Owners manage settings" on public.user_settings
  for all to authenticated using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);
create policy "Owners manage watch words" on public.watch_words
  for all to authenticated using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);
create policy "Signed-in users read shared keywords" on public.shared_keywords
  for select to authenticated using (true);
create policy "Owners read feedback" on public.feedback
  for select to authenticated using ((select auth.uid()) = user_id);
create policy "Owners submit feedback" on public.feedback
  for insert to authenticated with check ((select auth.uid()) = user_id);
