-- Synthetic requests only; the transaction is rolled back.
begin;
select set_config('request.headers', '{"cf-connecting-ip":"192.0.2.51"}', true);
do $$
declare
  v_word text;
  v_count integer;
begin
  select word into v_word from public.shared_keywords
    where word ~ '^[a-z]{3,32}$' limit 1;
  if v_word is null then raise exception 'Test needs one suitable shared keyword'; end if;
  perform public.submit_keyword_suggestions('d607ff9e-5ee8-43db-ad6d-f2d68785ced9', array[v_word]);
  perform public.submit_keyword_suggestions('d607ff9e-5ee8-43db-ad6d-f2d68785ced9', array[v_word]);
  select request_count into v_count from private.keyword_submission_limits
    where client_ip = '192.0.2.51'::inet;
  if v_count <> 1 then raise exception 'Retry was charged % times', v_count; end if;
  if not exists (select 1 from private.keyword_submission_requests
      where request_id = 'd607ff9e-5ee8-43db-ad6d-f2d68785ced9') then
    raise exception 'No-op request ID was not recorded';
  end if;
  if exists (select 1 from private.keyword_suggestions
      where request_id = 'd607ff9e-5ee8-43db-ad6d-f2d68785ced9') then
    raise exception 'A shared keyword was incorrectly queued';
  end if;
end $$;
rollback;
