# Forja — Worker de backup (Cloudflare + R2)

Nomes já fixados no app Android:

| Item | Nome |
|---|---|
| Worker | `forja-backup` |
| Bucket R2 | `forja-backups` |
| Binding R2 no Worker | `BACKUPS` |
| Secret do token | `SYNC_TOKEN` |
| Backup padrão no app | `forja-pessoal` |
| Rota | `/v1/backups/<backupId>/latest` |
| Versões | `/v1/backups/<backupId>/versions` (GET) |
| Versão | `/v1/backups/<backupId>/versions/<timestamp>.json` (GET) |
| Retenção | 8 versões por backup |

O bucket é privado: o único acesso é pelo Worker, autenticado com `SYNC_TOKEN`.

## Opção A — dashboard (sem instalar nada)

1. **R2** → *Create bucket* → nome `forja-backups` → região automática.
2. **Workers & Pages** → *Create* → *Worker* → nome `forja-backup` → *Deploy*.
3. Abra o Worker → *Edit code* → apague o exemplo e cole todo o conteúdo de
   `cloud/src/index.js` → *Deploy*.
4. No Worker, **Settings → Bindings**:
   - *R2 bucket binding*: variable name `BACKUPS`, bucket `forja-backups`.
5. **Settings → Variables and Secrets** → *Add* → tipo **Secret**:
   - nome `SYNC_TOKEN`, valor gerado por você (ex.: 32 bytes aleatórios).
   - Guarde o valor; ele será digitado no app.
6. Copie a URL `https://forja-backup.<sua-conta>.workers.dev`.
7. No app: **Ajustes → Backup na nuvem**:
   - URL do Worker, token, identificador `forja-pessoal`.
   - *Salvar* → *Testar* → *Enviar agora*.

## Opção B — CLI no WSL

```bash
cd /mnt/c/Scripts/Android/Forja/cloud
npm install          # instala o wrangler local
npx wrangler login
npx wrangler r2 bucket create forja-backups
npx wrangler secret put SYNC_TOKEN
npx wrangler deploy
npm test
```

O `wrangler.toml` já contém o binding `BACKUPS` e o bucket `forja-backups`.

## Teste local do Worker

```bash
cd /mnt/c/Scripts/Android/Forja/cloud
node --test test/worker.test.mjs
```

Sem dependências: usa `node:test` e um R2 em memória. O teste cobre token,
envio, HEAD, download, versionamento com retenção, id inválido, JSON inválido,
método errado e 404.

Para testar o app contra um Worker local, o Android exige HTTPS. Use um túnel
HTTPS ou `wrangler dev --remote`; não habilite HTTP em produção.

## Segurança

- `SYNC_TOKEN` nunca fica no código, no repositório ou no backup do Android;
  o app guarda o valor cifrado com AES/GCM e chave no Android Keystore.
- O Worker não lista backups, não tem CORS e não grava corpo/token em log.
- Limite de corpo: 30 MB. Apenas `PUT`, `GET` e `HEAD` na rota de backup.
- Rotação: troque o secret no Worker e salve o novo token no app.
- Restauração é manual e cria uma cópia local antes de importar.
