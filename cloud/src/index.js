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
 *   GET  /v1/backups/:backupId/versions
 *   GET  /v1/backups/:backupId/versions/:name
 *
 * O PUT grava a versão datada e o ponteiro latest. A retenção mantém as
 * MAX_VERSIONS mais recentes por backup.
 */

const MAX_BYTES = 30_000_000;
const MAX_VERSIONS = 8;
const ID_PATTERN = /^[a-z0-9-]{3,64}$/;
const VERSION_PATTERN = /^\d{13}-[a-z0-9]{1,16}\.json$/;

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

    const versionsMatch = url.pathname.match(
      /^\/v1\/backups\/([a-z0-9-]{3,64})\/versions\/?$/
    );
    if (versionsMatch) {
      if (request.method !== "GET") return methodNotAllowed();
      if (!ID_PATTERN.test(versionsMatch[1])) {
        return json({ error: "backup id inválido" }, 400);
      }
      return listVersions(env, versionsMatch[1]);
    }

    const versionMatch = url.pathname.match(
      /^\/v1\/backups\/([a-z0-9-]{3,64})\/versions\/([^/]+)$/
    );
    if (versionMatch) {
      if (request.method !== "GET") return methodNotAllowed();
      if (!ID_PATTERN.test(versionMatch[1])) {
        return json({ error: "backup id inválido" }, 400);
      }
      return readVersion(env, versionMatch[1], versionMatch[2]);
    }

    const match = url.pathname.match(/^\/v1\/backups\/([a-z0-9-]{3,64})\/latest\/?$/);
    if (!match || !ID_PATTERN.test(match[1])) {
      return json({ error: "backup id inválido" }, 400);
    }
    const backupId = match[1];
    const key = `backups/${backupId}/latest.json`;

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
      const declaredSize = Number(request.headers.get("content-length") || "0");
      if (declaredSize > MAX_BYTES) {
        return json({ error: "backup grande demais" }, 413);
      }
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
      const versionName = `${Date.now()}-${crypto.randomUUID().slice(0, 8)}.json`;
      const metadata = { sha256, uploadedAt };

      await env.BACKUPS.put(`backups/${backupId}/versions/${versionName}`, body, {
        httpMetadata: { contentType: "application/json; charset=utf-8" },
        customMetadata: metadata,
      });
      await env.BACKUPS.put(key, body, {
        httpMetadata: { contentType: "application/json; charset=utf-8" },
        customMetadata: metadata,
      });
      await pruneVersions(env, backupId);

      return json({ ok: true, sha256, uploadedAt, version: versionName });
    }

    return methodNotAllowed();
  },
};

async function listVersions(env, backupId) {
  const prefix = `backups/${backupId}/versions/`;
  const listed = await env.BACKUPS.list({ prefix });
  const versions = (listed.objects || [])
    .map((object) => {
      const name = object.key.split("/").pop() || "";
      const stamp = Number(name.split("-")[0]);
      return {
        name,
        size: object.size,
        uploadedAt: Number.isFinite(stamp)
          ? new Date(stamp).toISOString()
          : new Date().toISOString(),
      };
    })
    .filter((item) => VERSION_PATTERN.test(item.name))
    .sort((left, right) => right.name.localeCompare(left.name))
    .slice(0, MAX_VERSIONS);
  return json({ versions });
}

async function readVersion(env, backupId, rawName) {
  const name = decodeURIComponent(rawName);
  if (!VERSION_PATTERN.test(name)) {
    return json({ error: "versão inválida" }, 400);
  }
  const key = `backups/${backupId}/versions/${name}`;
  const object = await env.BACKUPS.get(key);
  if (!object) return json({ error: "versão não encontrada" }, 404);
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

async function pruneVersions(env, backupId) {
  const prefix = `backups/${backupId}/versions/`;
  const listed = await env.BACKUPS.list({ prefix });
  const keys = (listed.objects || [])
    .map((object) => object.key)
    .filter((key) => VERSION_PATTERN.test(key.split("/").pop() || ""))
    .sort()
    .reverse();
  for (const key of keys.slice(MAX_VERSIONS)) {
    await env.BACKUPS.delete(key);
  }
}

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
