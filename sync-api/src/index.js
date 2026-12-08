/**
 * Forja sync Worker — single-file, sem imports/npm deps.
 *
 * Bindings:
 *   DB    D1 database (users, items)
 *   FILES R2 bucket (backups zip)
 *   JWT_SECRET  secret (HS256)
 *
 * Rotas:
 *   GET  /health
 *   POST /auth/register   { email, password }
 *   POST /auth/login      { email, password }
 *   GET  /items           (Bearer)
 *   PUT  /items/:id       (Bearer) { data, updatedAt?, order? }
 *   DELETE /items/:id     (Bearer)
 *   GET  /backup          (Bearer) -> zip bytes
 *   PUT  /backup          (Bearer) body zip bytes
 */

const JWT_EXPIRY_DAYS = 30;
const PBKDF2_ITERATIONS = 100000;

export default {
  async fetch(request, env, ctx) {
    try {
      await ensureSchema(env);
      const url = new URL(request.url);
      const path = url.pathname;

      // CORS preflight
      if (request.method === "OPTIONS") {
        return cors(new Response(null, { status: 204 }));
      }

      if (path === "/health" && request.method === "GET") {
        return cors(json({ ok: true, service: "forja-sync" }));
      }

      if (path === "/auth/register" && request.method === "POST") {
        return cors(await register(request, env));
      }
      if (path === "/auth/login" && request.method === "POST") {
        return cors(await login(request, env));
      }

      // Bearer-protected
      const auth = request.headers.get("Authorization") || "";
      const token = auth.startsWith("Bearer ") ? auth.slice(7).trim() : "";
      if (!token) {
        // allow health already handled
        if (path !== "/health") return cors(json({ error: "unauthorized" }, 401));
      }
      let claims = null;
      if (token) {
        claims = await verifyJwt(token, env.JWT_SECRET);
        if (!claims) return cors(json({ error: "invalid token" }, 401));
      }

      // items
      const itemsMatch = path.match(/^\/items\/([^/]+)$/);
      if (path === "/items" && request.method === "GET") {
        return cors(await listItems(env, claims.sub));
      }
      if (itemsMatch && request.method === "PUT") {
        return cors(await upsertItem(request, env, claims.sub, decodeURIComponent(itemsMatch[1])));
      }
      if (itemsMatch && request.method === "DELETE") {
        return cors(await deleteItem(env, claims.sub, decodeURIComponent(itemsMatch[1])));
      }

      if (path === "/backup") {
        if (request.method === "GET") return cors(await downloadBackup(env, claims.sub));
        if (request.method === "PUT") return cors(await uploadBackup(request, env, claims.sub));
      }

      return cors(json({ error: "not found" }, 404));
    } catch (err) {
      return cors(json({ error: String(err && err.message ? err.message : err) }, 500));
    }
  },
};

async function ensureSchema(env) {
  await env.DB.exec("CREATE TABLE IF NOT EXISTS users (id TEXT PRIMARY KEY, email TEXT NOT NULL UNIQUE, password_hash TEXT NOT NULL, salt TEXT NOT NULL, created_at TEXT NOT NULL)");
  await env.DB.exec("CREATE TABLE IF NOT EXISTS items (id TEXT NOT NULL, user_id TEXT NOT NULL, data TEXT NOT NULL, updated_at TEXT NOT NULL, item_order INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (user_id, id))");
  await env.DB.exec("CREATE INDEX IF NOT EXISTS idx_items_user ON items(user_id)");
}

function json(value, status = 200) {
  return new Response(JSON.stringify(value), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" },
  });
}

function cors(res) {
  const headers = new Headers(res.headers);
  headers.set("access-control-allow-origin", "*");
  headers.set("access-control-allow-methods", "GET,POST,PUT,DELETE,OPTIONS");
  headers.set("access-control-allow-headers", "Authorization, Content-Type");
  return new Response(res.body, { status: res.status, headers });
}

// ---------- auth ----------

async function register(request, env) {
  let body;
  try { body = await request.json(); } catch (_) { return json({ error: "invalid json" }, 400); }
  const email = String(body.email || "").trim().toLowerCase();
  const password = String(body.password || "");
  if (!email || !password || password.length < 4) {
    return json({ error: "email e senha obrigatórios (senha min 4)" }, 400);
  }
  const existing = await env.DB.prepare("SELECT id FROM users WHERE email = ?").bind(email).first();
  if (existing) return json({ error: "email já cadastrado" }, 409);

  const userId = crypto.randomUUID();
  const salt = bytesToHex(crypto.getRandomValues(new Uint8Array(16)));
  const hash = await hashPassword(password, salt);
  const now = new Date().toISOString();
  await env.DB.prepare(
    "INSERT INTO users (id, email, password_hash, salt, created_at) VALUES (?,?,?,?,?)"
  ).bind(userId, email, hash, salt, now).run();

  const token = await signJwt({ sub: userId, email, exp: expiryEpoch() }, env.JWT_SECRET);
  return json({ ok: true, token, userId, email });
}

async function login(request, env) {
  let body;
  try { body = await request.json(); } catch (_) { return json({ error: "invalid json" }, 400); }
  const email = String(body.email || "").trim().toLowerCase();
  const password = String(body.password || "");
  const row = await env.DB.prepare(
    "SELECT id, password_hash, salt FROM users WHERE email = ?"
  ).bind(email).first();
  if (!row) return json({ error: "credenciais inválidas" }, 401);
  const hash = await hashPassword(password, row.salt);
  if (!safeEqual(hash, row.password_hash)) return json({ error: "credenciais inválidas" }, 401);
  const token = await signJwt({ sub: row.id, email, exp: expiryEpoch() }, env.JWT_SECRET);
  return json({ ok: true, token, userId: row.id, email });
}

// ---------- items ----------

async function listItems(env, userId) {
  const { results } = await env.DB.prepare(
    "SELECT id, data, updated_at, item_order FROM items WHERE user_id = ? ORDER BY item_order ASC, updated_at DESC"
  ).bind(userId).all();
  const items = (results || []).map((r) => ({
    id: r.id,
    data: safeJsonParse(r.data),
    updatedAt: r.updated_at,
    order: r.item_order,
  }));
  return json({ items });
}

async function upsertItem(request, env, userId, id) {
  let body;
  try { body = await request.json(); } catch (_) { return json({ error: "invalid json" }, 400); }
  const data = body.data !== undefined ? body.data : body;
  const updatedAt = body.updatedAt || new Date().toISOString();
  const order = (typeof body.order === "number") ? body.order : 0;
  const dataStr = JSON.stringify(data);
  await env.DB.prepare(
    `INSERT INTO items (id, user_id, data, updated_at, item_order) VALUES (?,?,?,?,?)
     ON CONFLICT(user_id, id) DO UPDATE SET data=excluded.data, updated_at=excluded.updated_at, item_order=excluded.item_order`
  ).bind(id, userId, dataStr, updatedAt, order).run();
  return json({ ok: true, id, updatedAt, order });
}

async function deleteItem(env, userId, id) {
  await env.DB.prepare("DELETE FROM items WHERE user_id = ? AND id = ?").bind(userId, id).run();
  return json({ ok: true });
}

// ---------- backup (zip) ----------

async function uploadBackup(request, env, userId) {
  const buf = await request.arrayBuffer();
  if (!buf || buf.byteLength === 0) return json({ error: "corpo vazio" }, 400);
  const key = `backups/${userId}/latest.zip`;
  await env.FILES.put(key, buf, {
    httpMetadata: { contentType: "application/zip" },
  });
  return json({ ok: true, size: buf.byteLength });
}

async function downloadBackup(env, userId) {
  const key = `backups/${userId}/latest.zip`;
  const obj = await env.FILES.get(key);
  if (!obj) return json({ error: "backup não encontrado" }, 404);
  return new Response(obj.body, {
    status: 200,
    headers: { "content-type": "application/zip", "cache-control": "no-store" },
  });
}

// ---------- helpers ----------

function expiryEpoch() {
  return Math.floor(Date.now() / 1000) + JWT_EXPIRY_DAYS * 24 * 60 * 60;
}

async function signJwt(payload, secret) {
  const header = { alg: "HS256", typ: "JWT" };
  const enc = (obj) => b64url(JSON.stringify(obj));
  const unsigned = `${enc(header)}.${enc(payload)}`;
  const key = await crypto.subtle.importKey(
    "raw", new TextEncoder().encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]
  );
  const sig = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(unsigned));
  return `${unsigned}.${b64urlBytes(new Uint8Array(sig))}`;
}

async function verifyJwt(token, secret) {
  const parts = token.split(".");
  if (parts.length !== 3) return null;
  const [h, p, s] = parts;
  const key = await crypto.subtle.importKey(
    "raw", new TextEncoder().encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["verify"]
  );
  const ok = await crypto.subtle.verify(
    "HMAC", key, b64urlToBytes(s), new TextEncoder().encode(`${h}.${p}`)
  );
  if (!ok) return null;
  let payload;
  try { payload = JSON.parse(new TextDecoder().decode(b64urlToBytes(p))); } catch (_) { return null; }
  if (payload.exp && Math.floor(Date.now() / 1000) > payload.exp) return null;
  return payload;
}

function b64url(str) {
  return btoa(str).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}
function b64urlBytes(bytes) {
  let bin = "";
  for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
  return btoa(bin).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}
function b64urlToBytes(str) {
  const pad = str.length % 4 === 0 ? "" : "=".repeat(4 - (str.length % 4));
  const b64 = (str + pad).replace(/-/g, "+").replace(/_/g, "/");
  const bin = atob(b64);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return bytes;
}

async function hashPassword(password, saltHex) {
  const salt = hexToBytes(saltHex);
  const keyMaterial = await crypto.subtle.importKey(
    "raw", new TextEncoder().encode(password), "PBKDF2", false, ["deriveBits"]
  );
  const bits = await crypto.subtle.deriveBits(
    { name: "PBKDF2", salt, iterations: PBKDF2_ITERATIONS, hash: "SHA-256" },
    keyMaterial,
    256
  );
  return bytesToHex(new Uint8Array(bits));
}

function bytesToHex(bytes) {
  return [...bytes].map((b) => b.toString(16).padStart(2, "0")).join("");
}
function hexToBytes(hex) {
  const out = new Uint8Array(hex.length / 2);
  for (let i = 0; i < out.length; i++) out[i] = parseInt(hex.slice(i * 2, i * 2 + 2), 16);
  return out;
}
function safeEqual(a, b) {
  if (a.length !== b.length) return false;
  let r = 0;
  for (let i = 0; i < a.length; i++) r |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return r === 0;
}
function safeJsonParse(s) {
  try { return JSON.parse(s); } catch (_) { return s; }
}
