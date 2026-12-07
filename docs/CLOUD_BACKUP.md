# Backup em nuvem — Cloudflare Worker + R2 (planejado)

> Status: implementado no app 1.9.0, versionado no app 1.10.0 e provisionado/testado na conta Cloudflare. Worker `forja-backup`, bucket R2 `forja-backups` (binding `BACKUPS`) e secret `SYNC_TOKEN` configurados; envio, restauração e versões anteriores verificados.

## Objetivo

Sincronizar o mesmo backup JSON que o app já exporta para uma pasta local, agora também com um Worker próprio e um bucket R2 privado. O envio é automático; a restauração é sempre manual e confirmada, para nunca sobrescrever dados locais sem o usuário pedir.

## Arquitetura

```
App Android
  └─ CloudBackupWorker (WorkManager, rede + opcional Wi-Fi)
       └─ HTTPS + Bearer token
            └─ Cloudflare Worker (valida, limita e fala com o R2)
                 └─ R2 privado: backups/<backupId>/latest.json
                                 backups/<backupId>/versions/<timestamp>-<sufixo>.json
```

- Sem domínio público no bucket; o R2 só é acessado pelo binding do Worker.
- O Worker não tem UI, cadastro ou listagem pública. É um cofre pessoal.
- O JSON é o mesmo `BackupManager` (versão 4), com exercícios, plano, sessões, séries, perfil, cardio e alongamentos.

## API proposta

Todas as rotas exigem `Authorization: Bearer <SYNC_TOKEN>` e HTTPS.

| Método | Rota | Uso |
|---|---|---|
| `GET` | `/v1/health` | teste de conexão do app |
| `HEAD` | `/v1/backups/:backupId/latest` | metadados (tamanho, sha256, uploadedAt) |
| `PUT` | `/v1/backups/:backupId/latest` | envia o JSON atual |
| `GET` | `/v1/backups/:backupId/latest` | baixa para restauração manual |
| `GET` | `/v1/backups/:backupId/versions` | lista as versões retidas (máx. 8) |
| `GET` | `/v1/backups/:backupId/versions/:name` | baixa uma versão específica |

Regras:

- `backupId`: `[a-z0-9-]{3,64}`, escolhido pelo usuário (ex.: `forja-pessoal`). É o que permite restaurar em um aparelho novo.
- Corpo máximo: 30 MB (mesmo limite do `BackupManager`). `Content-Type: application/json`.
- Respostas de erro curtas: `400` id inválido, `401` token, `413` grande demais, `405` método.
- `PUT` calcula SHA-256, grava a versão datada, atualiza `latest` e poda as versões além de 8; `HEAD` devolve `etag`, `uploadedAt` e `sha256`.
- O nome da versão segue `^\d{13}-[a-z0-9]{1,16}\.json$`; qualquer outro nome é recusado com `400`.
- O cliente repete falhas de rede e respostas 5xx/429 com backoff (3 tentativas).
- Sem CORS: o cliente é nativo. Se um dia houver web, liberar apenas a origem do app.

## Worker mínimo (esboço)

```js
export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.headers.get("Authorization") !== `Bearer ${env.SYNC_TOKEN}`) {
      return new Response("unauthorized", { status: 401 });
    }
    if (url.pathname === "/v1/health") {
      return Response.json({ ok: true });
    }

    const match = url.pathname.match(/^\/v1\/backups\/([a-z0-9-]{3,64})\/latest$/);
    if (!match) return new Response("not found", { status: 404 });
    const key = `backups/${match[1]}/latest.json`;

    if (request.method === "HEAD") {
      const head = await env.BACKUPS.head(key);
      if (!head) return new Response(null, { status: 404 });
      return new Response(null, {
        headers: {
          etag: head.httpEtag,
          "x-sha256": head.customMetadata?.sha256 ?? "",
          "x-uploaded-at": head.customMetadata?.uploadedAt ?? "",
        },
      });
    }

    if (request.method === "GET") {
      const object = await env.BACKUPS.get(key);
      if (!object) return new Response("not found", { status: 404 });
      return new Response(object.body, {
        headers: { "content-type": "application/json" },
      });
    }

    if (request.method === "PUT") {
      const text = await request.text();
      if (text.length > 30_000_000) {
        return new Response("too large", { status: 413 });
      }
      const bytes = new TextEncoder().encode(text);
      const digest = await crypto.subtle.digest("SHA-256", bytes);
      const sha256 = [...new Uint8Array(digest)]
        .map((b) => b.toString(16).padStart(2, "0")).join("");
      await env.BACKUPS.put(key, text, {
        httpMetadata: { contentType: "application/json" },
        customMetadata: {
          sha256,
          uploadedAt: new Date().toISOString(),
        },
      });
      return Response.json({ ok: true, sha256 });
    }

    return new Response("method not allowed", { status: 405 });
  },
};
```

`wrangler.toml` (modelo):

```toml
name = "forja-backup"
main = "src/index.js"
compatibility_date = "2026-12-01"

[[r2_buckets]]
binding = "BACKUPS"
bucket_name = "forja-backups"
```

Implantação (quando autorizado):

```bash
wrangler r2 bucket create forja-backups
wrangler secret put SYNC_TOKEN
wrangler deploy
```

## App Android

### Configuração

Em Ajustes → Backup:

- URL do Worker (HTTPS).
- Token (campo mascarado; armazenar em `EncryptedSharedPreferences` ou wrapper do Keystore, nunca em texto puro em backup do Android).
- `backupId` (padrão `forja-pessoal`).
- Opções: “enviar automaticamente”, “somente Wi-Fi”, “testar conexão”, “enviar agora”, “restaurar da nuvem”.

### Cliente e worker

- `CloudBackupClient` com `HttpURLConnection` (sem dependência nova), timeouts de 15–30 s e validação de HTTPS.
- Refatorar `BackupManager` para `exportJson(): String` e `export(uri)` reaproveitar essa string. O upload não depende de SAF.
- `CloudBackupWorker`: `PeriodicWorkRequest` semanal com `NetworkType.CONNECTED` (ou `UNMETERED` se “somente Wi-Fi”), `ExistingPeriodicWorkPolicy.KEEP`.
- Gating por hash: guardar `lastSyncedSha` e `lastSyncedAt`; se o JSON local tiver o mesmo SHA do servidor, não envia nada.
- Conflito: antes do `PUT`, `HEAD`; se `uploadedAt` do servidor for mais novo que o último sync e o SHA for diferente, **não sobrescrever**. Marcar “conflito” e mostrar aviso em Ajustes.

### Restauração

- Sempre manual e com confirmação.
- Antes de importar, gerar um backup local de segurança.
- Baixar para arquivo temporário, validar tamanho/versão, importar pela transação existente e limpar timers/treino ativo.
- Nunca apagar o backup da nuvem ao restaurar.

### Privacidade

- R2 privado e TLS; sem logs de corpo ou token.
- O JSON sobe em claro (proteção em repouso do R2). Fase futura: AES-GCM no cliente com frase-senha; se o usuário esquecer a frase, não há restauração — documentar.
- Excluir o token do backup do Android e das telas de diagnóstico.

## Fases

1. **Manual:** configuração, testar conexão, enviar agora, restaurar com confirmação. (concluído e verificado em aparelho)
2. **Automático:** worker semanal + hash + tratamento de conflito + aviso. (concluído e verificado em aparelho)
3. **Histórico:** snapshots por timestamp com retenção de 8 versões e botão “escolher versão”. (concluído)
4. **Segurança extra:** tokens por aparelho (KV) e criptografia no cliente.

## Critérios de aceite

- `PUT`/`GET`/`HEAD` funcionam; `401`, `400`, `413` e `405` cobertos por teste do Worker.
- Dois aparelhos com o mesmo `backupId` e token: enviar em um e restaurar no outro.
- Sem rede, o worker falha de forma silenciosa e tenta de novo; nenhum dado local é alterado.
- Servidor mais novo + local mais novo = conflito visível, sem sobrescrita automática.
- Backup restaurado mantém contagens de exercícios, sessões, séries, plano e alongamentos.
- `wrangler dev` testado localmente antes de qualquer deploy.

## Custo e limites

- R2: 10 GB gratuitos; backups JSON são pequenos (o APK tem 53 MB, mas o JSON é uma fração disso).
- Workers: plano gratuito cobre folgado um envio semanal.
- Requer conta Cloudflare e autorização explícita para criar bucket, secret e deploy.

## Fora de escopo

- Sincronização bidirecional automática e merge de registros (IDs locais tornam isso caro e arriscado).
- Compartilhamento entre usuários, cadastro/login, listagem pública.
- Backup de mídia (imagens/vídeos); o JSON referencia a mídia, não a transporta.
