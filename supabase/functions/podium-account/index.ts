// Public sign-up for usernames only. Never accept a real email, role, ID or claims.
// Normal sign-in, password verification and token refresh belong to Supabase Auth.
const base = Deno.env.get("SUPABASE_URL")!;
const admin = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const client = "sb_publishable_D-KH0fDAYpEgSBF4dgLXdQ_UW0aHSeq";
const reply = (status: number) => Response.json({ok: status === 200}, {
  status, headers: {"Cache-Control": "no-store"},
});
const post = (path: string, body: object, key = admin) =>
  fetch(base + path, {
    method: "POST",
    headers: { apikey: key, "Content-Type": "application/json",
      ...(key === admin ? {Authorization: "Bearer " + admin} : {}) },
    body: JSON.stringify(body),
  });

Deno.serve(async (req) => {
  if (req.method !== "POST" || req.headers.get("apikey") !== client) return reply(403);
  const length = Number(req.headers.get("content-length"));
  if (!length || length > 1024) return reply(400);
  try {
    const {username, password, action} = await req.json();
    if (typeof username !== "string" || !/^[a-z0-9_]{3,24}$/.test(username)
        || typeof password !== "string" || password.length < 10
        || new TextEncoder().encode(password).length > 72) return reply(400);
    // Internal, non-deliverable Auth identifier. No email ownership is asserted.
    const email = username + "@login.podiumair.invalid";
    if (action === "delete") {
      // Derive the target exclusively from freshly verified credentials.
      const auth = await post("/auth/v1/token?grant_type=password", {email,password}, client);
      if (!auth.ok) return reply(auth.status === 429 ? 429 : 401);
      const {user} = await auth.json();
      if (!user?.id || user.email !== email) return reply(401);
      const deleted = await fetch(base + "/auth/v1/admin/users/" + encodeURIComponent(user.id), {
        method: "DELETE", headers: {apikey: admin, Authorization: "Bearer " + admin},
      });
      return reply(deleted.ok ? 200 : 503);
    }
    if (action !== "register") return reply(400);
    const source = req.headers.get("cf-connecting-ip")
      ?? req.headers.get("x-forwarded-for")?.split(",").at(-1)?.trim() ?? "unknown";
    const bytes = new TextEncoder().encode(admin + ":" + source);
    const source_hash = Array.from(new Uint8Array(await crypto.subtle.digest("SHA-256", bytes)))
      .map(v => v.toString(16).padStart(2,"0")).join("");
    const slot = await post("/rest/v1/rpc/podium_registration_slot", {source_hash});
    if (!slot.ok) return reply(503);
    if (await slot.json() !== true) return reply(429);
    const created = await post("/auth/v1/admin/users", {email, password, email_confirm: true});
    if (created.ok) return reply(200);
    const error = await created.json();
    if (["email_exists","user_already_exists"].includes(error.error_code) || created.status === 422)
      return reply(409);
    return reply(created.status === 429 ? 429 : 503);
  } catch {
    return reply(400);
  }
});
