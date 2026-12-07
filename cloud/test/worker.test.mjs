import test from "node:test";
import assert from "node:assert/strict";
import worker from "../src/index.js";

class MemoryBucket {
  constructor() {
    this.objects = new Map();
  }

  async head(key) {
    const object = this.objects.get(key);
    if (!object) return null;
    return {
      httpEtag: `"${object.customMetadata.sha256}"`,
      customMetadata: object.customMetadata,
      size: object.size,
    };
  }

  async get(key) {
    const object = this.objects.get(key);
    if (!object) return null;
    return {
      body: object.body,
      size: object.size,
      customMetadata: object.customMetadata,
    };
  }

  async put(key, body, options) {
    this.objects.set(key, {
      body,
      size: body.byteLength ?? body.length,
      customMetadata: options.customMetadata,
    });
  }

  async list({ prefix = "" } = {}) {
    const objects = [...this.objects.entries()]
      .filter(([key]) => key.startsWith(prefix))
      .map(([key, object]) => ({ key, size: object.size }));
    return { objects };
  }

  async delete(key) {
    this.objects.delete(key);
  }
}

function environment() {
  return { SYNC_TOKEN: "segredo-de-teste", BACKUPS: new MemoryBucket() };
}

function request(path, options = {}) {
  return new Request(`https://worker.test${path}`, options);
}

const auth = { Authorization: "Bearer segredo-de-teste" };
const backupId = "forja-pessoal";

test("health exige token", async () => {
  const env = environment();
  const unauthorized = await worker.fetch(request("/v1/health"), env);
  assert.equal(unauthorized.status, 401);

  const ok = await worker.fetch(request("/v1/health", { headers: auth }), env);
  assert.equal(ok.status, 200);
  assert.deepEqual(await ok.json(), { ok: true, service: "forja-backup" });
});

test("envia, consulta e baixa o backup", async () => {
  const env = environment();
  const payload = JSON.stringify({ version: 4, sessions: [], setRecords: [] });

  const put = await worker.fetch(
    request(`/v1/backups/${backupId}/latest`, {
      method: "PUT",
      headers: { ...auth, "Content-Type": "application/json" },
      body: payload,
    }),
    env
  );
  assert.equal(put.status, 200);
  const uploaded = await put.json();
  assert.equal(uploaded.ok, true);
  assert.match(uploaded.sha256, /^[a-f0-9]{64}$/);

  const head = await worker.fetch(
    request(`/v1/backups/${backupId}/latest`, { method: "HEAD", headers: auth }),
    env
  );
  assert.equal(head.status, 200);
  assert.equal(head.headers.get("x-sha256"), uploaded.sha256);

  const get = await worker.fetch(
    request(`/v1/backups/${backupId}/latest`, { headers: auth }),
    env
  );
  assert.equal(get.status, 200);
  assert.equal(await get.text(), payload);
  assert.equal(get.headers.get("x-sha256"), uploaded.sha256);
});

test("recusa id inválido, JSON inválido e método errado", async () => {
  const env = environment();
  const invalidId = await worker.fetch(
    request("/v1/backups/AB/latest", { headers: auth }),
    env
  );
  assert.equal(invalidId.status, 400);

  const invalidJson = await worker.fetch(
    request(`/v1/backups/${backupId}/latest`, {
      method: "PUT",
      headers: { ...auth, "Content-Type": "application/json" },
      body: "{",
    }),
    env
  );
  assert.equal(invalidJson.status, 400);

  const wrongMethod = await worker.fetch(
    request(`/v1/backups/${backupId}/latest`, { method: "DELETE", headers: auth }),
    env
  );
  assert.equal(wrongMethod.status, 405);
});

test("versiona com retenção e permite baixar uma versão", async () => {
  const env = environment();
  for (let index = 0; index < 10; index += 1) {
    const put = await worker.fetch(
      request(`/v1/backups/${backupId}/latest`, {
        method: "PUT",
        headers: { ...auth, "Content-Type": "application/json" },
        body: JSON.stringify({ version: 4, index }),
      }),
      env
    );
    assert.equal(put.status, 200);
    await new Promise((resolve) => setTimeout(resolve, 3));
  }

  const listed = await worker.fetch(
    request(`/v1/backups/${backupId}/versions`, { headers: auth }),
    env
  );
  assert.equal(listed.status, 200);
  const { versions } = await listed.json();
  assert.equal(versions.length, 8);
  assert.match(versions[0].name, /^\d{13}-[a-z0-9]{1,16}\.json$/);

  const download = await worker.fetch(
    request(`/v1/backups/${backupId}/versions/${versions[0].name}`, { headers: auth }),
    env
  );
  assert.equal(download.status, 200);
  assert.match(await download.text(), /"index"/);

  const invalid = await worker.fetch(
    request(`/v1/backups/${backupId}/versions/..%2Fevil`, { headers: auth }),
    env
  );
  assert.equal(invalid.status, 400);
});

test("backup inexistente devolve 404", async () => {
  const env = environment();
  const head = await worker.fetch(
    request(`/v1/backups/${backupId}/latest`, { method: "HEAD", headers: auth }),
    env
  );
  assert.equal(head.status, 404);

  const get = await worker.fetch(
    request(`/v1/backups/${backupId}/latest`, { headers: auth }),
    env
  );
  assert.equal(get.status, 404);
});
