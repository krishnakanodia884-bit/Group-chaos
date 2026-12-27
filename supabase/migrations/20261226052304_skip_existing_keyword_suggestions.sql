create or replace function public.submit_keyword_suggestions(p_request_id uuid, p_words text[])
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
    select p_request_id, x.word from (select distinct unnest(p_words) as word) x
    where not exists (select 1 from public.shared_keywords k where lower(trim(k.word)) = x.word)
      and not exists (select 1 from private.keyword_suggestions s where s.word = x.word);
end;
$$;
