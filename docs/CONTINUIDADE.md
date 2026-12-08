# Continuidade — Forja

## Sincronização online (offline-first)

- Backend: `sync-api/` (Cloudflare Worker + D1 + R2). URL: https://forja-sync.sky-rel-9ae.workers.dev
- Cliente: `app/src/main/java/com/pessoal/forja/sync/SyncManager.kt` + `SyncActivity.kt`.
- Prefs: `serverUrl`, `email`, `token`, `userId`, `lastSyncAt`, `autoSyncEnabled`, `wifiOnly`, `lastAutoSyncAt`, `conflict` (SharedPreferences "sync").
- Backup automático: `sync/SyncBackupWorker.kt` (WorkManager, 7 dias). Ativado em SyncActivity ("BACKUP AUTOMÁTICO" + "Só Wi-Fi").
- Conflito: push checa remoto antes de sobrescrever; UI oferece "Enviar mesmo assim (sobrescreve a nuvem)" ou "Restaurar da nuvem".
- Backup na nuvem antigo (CloudBackup) removido; usar apenas sync.
- Rede opcional: falhas não quebram o app offline.

## Reordenação manual

- PlanEditor: menu ⋮ com ▲ Subir, ▼ Descer, ⤒ Topo, ⤓ Final.
- Campo `order` persistido em JSON (backup) e sincronizado.

## Build

```bash
MSYS2_ARG_CONV_EXCL='*' wsl.exe -d Ubuntu bash -lc 'export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64; cd /mnt/c/Scripts/Android/Forja && bash ./gradlew compileDebugKotlin'
```
