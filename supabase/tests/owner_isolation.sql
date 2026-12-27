-- Run against a disposable test database, or in a SQL session that permits
-- transactions. All synthetic users and rows are rolled back at the end.
begin;

insert into auth.users (id, aud, role, email) values
  ('1adad3e1-a671-4c66-8d2f-b907c5c02777', 'authenticated', 'authenticated', 'rls-test-a@example.invalid'),
  ('2adad3e1-a671-4c66-8d2f-b907c5c02777', 'authenticated', 'authenticated', 'rls-test-b@example.invalid');
insert into public.user_settings(user_id, settings) values
  ('1adad3e1-a671-4c66-8d2f-b907c5c02777', '{"theme":"light"}'),
  ('2adad3e1-a671-4c66-8d2f-b907c5c02777', '{"theme":"dark"}');
insert into public.watch_words(user_id, word) values
  ('1adad3e1-a671-4c66-8d2f-b907c5c02777', 'synthetic-one'),
  ('2adad3e1-a671-4c66-8d2f-b907c5c02777', 'synthetic-two');
insert into public.feedback(user_id, type, note, app_version) values
  ('1adad3e1-a671-4c66-8d2f-b907c5c02777', 'test', 'synthetic-one', 'test'),
  ('2adad3e1-a671-4c66-8d2f-b907c5c02777', 'test', 'synthetic-two', 'test');

set local role authenticated;
select set_config('request.jwt.claims', '{"sub":"1adad3e1-a671-4c66-8d2f-b907c5c02777","role":"authenticated"}', true);
do $$
declare affected integer;
begin
  if (select count(*) from public.user_settings) <> 1
     or (select count(*) from public.watch_words) <> 1
     or (select count(*) from public.feedback) <> 1 then
    raise exception 'User A can see the wrong number of rows';
  end if;
  update public.user_settings set settings = '{"modified":true}'
    where user_id = '2adad3e1-a671-4c66-8d2f-b907c5c02777';
  get diagnostics affected = row_count;
  if affected <> 0 then raise exception 'User A modified user B settings'; end if;
  delete from public.watch_words where user_id = '2adad3e1-a671-4c66-8d2f-b907c5c02777';
  get diagnostics affected = row_count;
  if affected <> 0 then raise exception 'User A deleted user B watch words'; end if;
  begin
    insert into public.user_settings(user_id) values ('2adad3e1-a671-4c66-8d2f-b907c5c02777');
    raise exception 'User A inserted user B settings';
  exception when insufficient_privilege then null;
  end;
  begin
    update public.watch_words set user_id = '2adad3e1-a671-4c66-8d2f-b907c5c02777'
      where user_id = '1adad3e1-a671-4c66-8d2f-b907c5c02777';
    raise exception 'User A reassigned their watch word';
  exception when insufficient_privilege then null;
  end;
end $$;

select set_config('request.jwt.claims', '{"sub":"2adad3e1-a671-4c66-8d2f-b907c5c02777","role":"authenticated"}', true);
do $$
begin
  if (select count(*) from public.user_settings) <> 1
     or (select count(*) from public.watch_words) <> 1
     or (select count(*) from public.feedback) <> 1 then
    raise exception 'User B can see the wrong number of rows';
  end if;
end $$;
rollback;
