import test from 'node:test';
import assert from 'node:assert/strict';

let handler;
globalThis.Deno = {
  env: { get: (key) => ({ SUPABASE_URL: 'https://example.invalid', SUPABASE_SERVICE_ROLE_KEY: 'test-service-key' })[key] },
  serve: (fn) => { handler = fn; },
};
await import('../functions/delete-account/index.ts');

test('rejects an unauthenticated request without calling Auth', async () => {
  globalThis.fetch = () => { throw new Error('unexpected request'); };
  const response = await handler(new Request('https://example.invalid', { method: 'POST' }));
  assert.equal(response.status, 401);
});

test('deletes only the identity returned by Auth, ignoring request data', async () => {
  const calls = [];
  const id = '3adad3e1-a671-4c66-8d2f-b907c5c02777';
  globalThis.fetch = async (url, options) => {
    calls.push({ url, options });
    return calls.length === 1
      ? Response.json({ id })
      : new Response(null, { status: 204 });
  };
  const response = await handler(new Request('https://example.invalid', {
    method: 'POST', headers: { authorization: 'Bearer test-user-token' },
    body: JSON.stringify({ id: 'attacker-selected-id' }),
  }));
  assert.equal(response.status, 204);
  assert.equal(calls[0].options.headers.authorization, 'Bearer test-user-token');
  assert.equal(calls[1].url, `https://example.invalid/auth/v1/admin/users/${id}`);
  assert.equal(await response.text(), '');
});

test('never deletes when token verification fails', async () => {
  let calls = 0;
  globalThis.fetch = async () => { calls++; return new Response(null, { status: 401 }); };
  const response = await handler(new Request('https://example.invalid', {
    method: 'POST', headers: { authorization: 'Bearer invalid' },
  }));
  assert.equal(response.status, 401);
  assert.equal(calls, 1);
});
