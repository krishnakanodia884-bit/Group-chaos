-- Remember successful request IDs even when every suggested word already
-- exists. IDs are random client-generated UUIDs; no chat text is stored here.
create table private.keyword_submission_requests (
  request_id uuid primary key,
  created_at timestamptz not null default now()
);
alter table private.keyword_submission_requests enable row level security;
revoke all on private.keyword_submission_requests from public, anon, authenticated;
create index keyword_submission_requests_created_idx
  on private.keyword_submission_requests (created_at);

create or replace function public.submit_keyword_suggestions(p_request_id uuid, p_words text[])
returns void language plpgsql security definer set search_path = '' as $$
declare
  w text;
  headers jsonb := coalesce(nullif(current_setting('request.headers', true), ''), '{}')::jsonb;
  v_client_ip inet;
begin
  if p_request_id is null or p_words is null or cardinality(p_words) not between 1 and 10 then
    raise exception 'Invalid submission' using errcode = '22023';
  end if;
  foreach w in array p_words loop
    if w is null or w !~ '^[[:alpha:]]{3,32}$' or w <> lower(w) then
      raise exception 'Invalid submission' using errcode = '22023';
    end if;
  end loop;
  if nullif(headers ->> 'cf-connecting-ip', '') is null then
    raise exception 'Submission temporarily unavailable' using errcode = 'P0001';
  end if;
  v_client_ip := (headers ->> 'cf-connecting-ip')::inet;
  perform pg_catalog.pg_advisory_xact_lock(57392118);
  if exists (select 1 from private.keyword_submission_requests where request_id = p_request_id)
     or exists (select 1 from private.keyword_suggestions where request_id = p_request_id) then
    return;
  end if;
  delete from private.keyword_submission_requests where created_at < now() - interval '1 day';
  delete from private.keyword_submission_limits where window_start < now() - interval '1 hour';
  if (select count(*) from private.keyword_submission_requests) >= 10000 then
    raise exception 'Submission limit reached' using errcode = 'P0001';
  end if;
  if not exists (select 1 from private.keyword_submission_limits l where l.client_ip = v_client_ip)
     and (select count(*) from private.keyword_submission_limits) >= 1000 then
    raise exception 'Submission limit reached' using errcode = 'P0001';
  end if;
  insert into private.keyword_submission_limits as l (client_ip, window_start, request_count)
  values (v_client_ip, now(), 1)
  on conflict (client_ip) do update set request_count = l.request_count + 1
  where l.request_count < 30;
  if not found then raise exception 'Submission limit reached' using errcode = 'P0001'; end if;
  if (select count(*) from private.keyword_suggestions where created_at >= now() - interval '1 day') + cardinality(p_words) > 200
     or (select count(*) from private.keyword_suggestions) + cardinality(p_words) > 5000 then
    raise exception 'Submission limit reached' using errcode = 'P0001';
  end if;
  insert into private.keyword_suggestions(request_id, word)
    select p_request_id, x.word from (select distinct unnest(p_words) as word) x
    where not exists (select 1 from public.shared_keywords k where lower(trim(k.word)) = x.word)
      and not exists (select 1 from private.keyword_suggestions s where s.word = x.word);
  insert into private.keyword_submission_requests(request_id) values (p_request_id);
end;
$$;
