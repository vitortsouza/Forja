/**
 * Forja backup Worker — single-file, sem imports.
 *
 * Bindings:
 *   BACKUPS     R2 bucket binding (bucket: forja-backups)
 *   SYNC_TOKEN  secret com o token usado pelo app
 *
 * Rotas:
 *   GET  /v1/health
 *   HEAD /v1/backups/:backupId/latest
 *   GET  /v1/backups/:backupId/latest
 *   PUT  /v1/backups/:backupId/latest
 */

const MAX_BYTES = 30_000_000;
const ID_PATTERN = /^[a-z0-9-]{3,64}$/;

export default {
  async fetch(request, env) {
    if (!env.SYNC_TOKEN) {
      return json({ error: "SYNC_TOKEN não configurado" }, 500);
    }

    const authorization = request.headers.get("Authorization") || "";
    if (!safeEqual(authorization, `Bearer ${env.SYNC_TOKEN}`)) {
      return json({ error: "unauthorized" }, 401);
    }

    const url = new URL(request.url);

    if (url.pathname === "/v1/health") {
      if (request.method !== "GET") return methodNotAllowed();
      return json({ ok: true, service: "forja-backup" });
    }

    const match = url.pathname.match(/^\/v1\/backups\/([a-z0-9-]{3,64})\/latest\/?$/);
    if (!match || !ID_PATTERN.test(match[1])) {
      return json({ error: "backup id inválido" }, 400);
    }
    const key = `backups/${match[1]}/latest.json`;

    if (request.method === "HEAD") {
      const head = await env.BACKUPS.head(key);
      if (!head) return new Response(null, { status: 404 });
      return new Response(null, {
        status: 200,
        headers: {
          etag: head.httpEtag,
          "x-sha256": (head.customMetadata && head.customMetadata.sha256) || "",
          "x-uploaded-at": (head.customMetadata && head.customMetadata.uploadedAt) || "",
          "cache-control": "no-store",
        },
      });
    }

    if (request.method === "GET") {
      const object = await env.BACKUPS.get(key);
      if (!object) return json({ error: "backup não encontrado" }, 404);
      return new Response(object.body, {
        status: 200,
        headers: {
          "content-type": "application/json; charset=utf-8",
          "content-length": String(object.size),
          "x-sha256": (object.customMetadata && object.customMetadata.sha256) || "",
          "x-uploaded-at": (object.customMetadata && object.customMetadata.uploadedAt) || "",
          "cache-control": "no-store",
        },
      });
    }

    if (request.method === "PUT") {
      const body = await request.arrayBuffer();
      if (body.byteLength === 0) return json({ error: "corpo vazio" }, 400);
      if (body.byteLength > MAX_BYTES) return json({ error: "backup grande demais" }, 413);

      try {
        JSON.parse(new TextDecoder("utf-8", { fatal: true }).decode(body));
      } catch (_) {
        return json({ error: "JSON inválido" }, 400);
      }

      const sha256 = await sha256Hex(body);
      const uploadedAt = new Date().toISOString();
      await env.BACKUPS.put(key, body, {
        httpMetadata: { contentType: "application/json; charset=utf-8" },
        customMetadata: { sha256, uploadedAt },
      });
      return json({ ok: true, sha256, uploadedAt });
    }

    return methodNotAllowed();
  },
};

function json(value, status = 200) {
  return new Response(JSON.stringify(value), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
    },
  });
}

function methodNotAllowed() {
  return json({ error: "method not allowed" }, 405);
}

function safeEqual(left, right) {
  if (left.length !== right.length) return false;
  let result = 0;
  for (let index = 0; index < left.length; index += 1) {
    result |= left.charCodeAt(index) ^ right.charCodeAt(index);
  }
  return result === 0;
}

async function sha256Hex(buffer) {
  const digest = await crypto.subtle.digest("SHA-256", buffer);
  return [...new Uint8Array(digest)]
    .map((byte) => byte.toString(16).padStart(2, "0"))
    .join("");
}
