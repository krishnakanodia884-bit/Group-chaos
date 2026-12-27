-- The curated list is public; suggestions are private to project administrators.
grant select on public.shared_keywords to anon;
create policy "Everyone reads curated keywords" on public.shared_keywords
  for select to anon using (true);

create unique index if not exists shared_keywords_normalized_word_idx
  on public.shared_keywords (lower(trim(word)));

insert into public.shared_keywords (word, language, category)
values ('cancelled', 'en', 'schedule'), ('postponed', 'en', 'schedule'),
       ('rescheduled', 'en', 'schedule'), ('deadline', 'en', 'deadline'),
       ('shift', 'en', 'schedule'), ('venue', 'en', 'location'),
       ('exam', 'en', 'academic'), ('quiz', 'en', 'academic'),
       ('submission', 'en', 'deadline')
on conflict do nothing;

create schema if not exists private;
revoke all on schema private from public, anon, authenticated;
create table private.keyword_suggestions (
  id bigint generated always as identity primary key,
  request_id uuid not null,
  word text not null check (char_length(word) between 3 and 32),
  created_at timestamptz not null default now(),
  unique (request_id, word)
);
alter table private.keyword_suggestions enable row level security;
revoke all on private.keyword_suggestions from public, anon, authenticated;
create index keyword_suggestions_created_at_idx on private.keyword_suggestions (created_at);

-- Only individual words are accepted. The daily and total bounds limit database
-- growth from anonymous submissions; they do not replace upstream abuse controls.
create function public.submit_keyword_suggestions(p_request_id uuid, p_words text[])
returns void language plpgsql security definer set search_path = '' as $$
declare w text;
begin
  if p_request_id is null or p_words is null or cardinality(p_words) not between 1 and 10 then
    raise exception 'Invalid submission' using errcode = '22023';
  end if;
  foreach w in array p_words loop
    if w is null or w !~ '^[[:alpha:]]{3,32}$' or w <> lower(w) then
      raise exception 'Invalid submission' using errcode = '22023';
    end if;
  end loop;
  perform pg_catalog.pg_advisory_xact_lock(57392118);
  if exists (select 1 from private.keyword_suggestions where request_id = p_request_id) then
    return;
  end if;
  if (select count(*) from private.keyword_suggestions where created_at >= now() - interval '1 day') + cardinality(p_words) > 200
     or (select count(*) from private.keyword_suggestions) + cardinality(p_words) > 5000 then
    raise exception 'Submission limit reached' using errcode = 'P0001';
  end if;
  insert into private.keyword_suggestions(request_id, word)
    select p_request_id, x.word from (select distinct unnest(p_words) as word) x;
end;
$$;
revoke all on function public.submit_keyword_suggestions(uuid, text[]) from public;
grant execute on function public.submit_keyword_suggestions(uuid, text[]) to anon, authenticated;
