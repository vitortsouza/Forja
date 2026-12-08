# Forja Sync API (Cloudflare Workers + D1 + R2)

Worker single-file em `src/index.js`, sem dependencias npm.

## Bindings

- `DB` — D1 (tabelas `users`, `items`)
- `FILES` — R2 (backups zip por usuario)
- `JWT_SECRET` — secret HS256 (30 dias)

## Endpoints

- `GET /health`
- `POST /auth/register` `{ email, password }`
- `POST /auth/login` `{ email, password }`
- `GET /items` (Bearer)
- `PUT /items/:id` (Bearer) `{ data, updatedAt?, order? }`
- `DELETE /items/:id` (Bearer)
- `GET /backup` (Bearer) -> zip
- `PUT /backup` (Bearer) body zip

## Provisionamento (WSL)

```bash
cd /mnt/c/Scripts/Android/Forja/sync-api
source /home/vitor/.nvm/nvm.sh
wrangler d1 create forja-sync-db
wrangler r2 bucket create forja-sync-files
# preencher database_id no wrangler.toml
echo "<secret>" > .secrets/jwt_secret.txt  # gitignored
wrangler secret put JWT_SECRET < .secrets/jwt_secret.txt
wrangler deploy
```

## Teste

```bash
curl https://<worker>.workers.dev/health
curl -X POST .../auth/register -d '{"email":"a@b.com","password":"1234"}'
```
