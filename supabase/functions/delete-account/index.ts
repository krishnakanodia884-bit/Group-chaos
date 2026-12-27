// The server verifies the caller with Auth and derives the user ID from that
// verified identity. The service key is supplied by Supabase, never the app.
Deno.serve(async (request: Request) => {
  if (request.method !== "POST") return new Response(null, { status: 405 });
  const authorization = request.headers.get("authorization");
  const url = Deno.env.get("SUPABASE_URL");
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!authorization?.startsWith("Bearer ") || !url || !serviceKey) {
    return new Response(null, { status: 401 });
  }
  try {
    const userResponse = await fetch(`${url}/auth/v1/user`, {
      headers: { apikey: serviceKey, authorization },
    });
    if (!userResponse.ok) return new Response(null, { status: 401 });
    const user = await userResponse.json();
    if (typeof user.id !== "string" || !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(user.id)) {
      return new Response(null, { status: 401 });
    }
    const deletion = await fetch(`${url}/auth/v1/admin/users/${user.id}`, {
      method: "DELETE",
      headers: { apikey: serviceKey, authorization: `Bearer ${serviceKey}` },
    });
    if (!deletion.ok) return new Response(null, { status: 502 });
    return new Response(null, { status: 204 });
  } catch {
    return new Response(null, { status: 503 });
  }
});
