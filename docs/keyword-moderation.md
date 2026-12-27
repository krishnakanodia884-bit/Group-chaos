# Reviewing suggested keywords

The app sends only words explicitly selected by a user. Suggestions are private and do not become shared keywords until you approve them. A word may still be a person's name or other private information. Do not publish personal information.

Open the SQL Editor in the Mumbai Supabase project. To view the queue, run:

```sql
select id, word, created_at
from private.keyword_suggestions
order by created_at, id;
```

To approve one suggestion, replace `123` with its ID and choose a language and category. Check the word in the queue first. This copies the word to the list that app users can download, then removes that queue item:

```sql
begin;
insert into public.shared_keywords (word, language, category)
select word, 'en', 'general'
from private.keyword_suggestions
where id = 123
on conflict do nothing;
delete from private.keyword_suggestions where id = 123;
commit;
```

To reject a suggestion, delete its queue item after checking the ID:

```sql
delete from private.keyword_suggestions where id = 123;
```

Suggestions remain until removed. Anonymous clients cannot read the queue or modify the shared list. Submission uses an intentionally public security-definer database function, restricted to validating and queueing words. Supabase's security advisor reports this public function for review; it is necessary for this account-free flow, and should be reassessed before broad launch. Submission is limited to ten individual words per request. The database limits each network address to 30 batches per hour and enforces global daily and queue-size limits; these limits reduce abuse but cannot prevent distributed attacks. Addresses are stored in a private rate-limit table; entries older than one hour are removed on the next successful submission. Monitor the queue and Supabase usage, and consider additional abuse prevention before a broad launch. Do not place administrator or service keys in the app.
