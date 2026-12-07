# Troubleshooting e recuperação

Guia curto para problemas de build, dados e sessões. O app é offline e pessoal;
o diagnóstico local fica em **Ajustes → Saúde dos dados e diagnóstico**.

## Build

### `compileDebugKotlin` / `assembleDebug` falham no WSL

1. Confirme JDK 17 e SDK:
   ```bash
   java -version
   ls "$HOME/android-sdk/platforms"
   ```
2. Limpe caches gerados:
   ```bash
   ./gradlew --stop
   ./gradlew clean
   ```
3. Rode sem daemon e com log completo:
   ```bash
   ./gradlew compileDebugKotlin --no-daemon --stacktrace
   ```

### `Cannot allocate memory` em `packageRelease`

O empacotamento do APK consome mais memória que a compilação. Em WSL com pouca
RAM, reduza os heaps só para essa tarefa:

```bash
./gradlew --stop
./gradlew assembleRelease \
  -Dorg.gradle.jvmargs='-Xmx1536m' \
  -Dkotlin.daemon.jvmargs='-Xmx1024m'
```

O `gradle.properties` do projeto usa `-Xmx2g` e `-Xmx1g` para o daemon Kotlin,
valores que funcionam no WSL com pouca RAM (o release foi validado com 1536m).
Se o erro persistir, feche outros JVMs/IDE e verifique `free -m`. O CI usa o
padrão do runner e não precisa desses ajustes.

### Release assinado

O build assina apenas quando as variáveis existem:
`FORJA_KEYSTORE_PATH`, `FORJA_KEYSTORE_PASSWORD`, `FORJA_KEY_ALIAS`,
`FORJA_KEY_PASSWORD`. Sem elas, `assembleRelease` gera APK não assinado e o build
continua passando (útil para PRs). Nunca versione o keystore (já está no
`.gitignore`).

### detekt falha

A configuração fica em `config/detekt/detekt.yml` e mantém apenas
`potential-bugs` e `coroutines`. Para ver o relatório HTML:
`app/build/reports/detekt/detekt.html`. Rode `./gradlew detekt` antes do commit.

## Banco e catálogos

- Erro de SQLite na abertura: exporte um backup JSON se possível; depois limpe
  os dados do app (Android → Forja → Armazenamento) e reimporte.
- Catálogo vazio/antigo de alongamentos: a versão é reconciliada na abertura;
  se persistir, limpe os dados e reabra (a mídia dos alongamentos vem do APK).
- Migrações: Room sobe de v1 a v7. `fallbackToDestructiveMigrationOnDowngrade`
  só atua em downgrade — não faça downgrade de APK com dados importantes.

## Sessões

### Treino não encerra sozinho

Verifique **Ajustes → Concluir automaticamente**. O encerramento automático
considera apenas séries de trabalho (aquecimento não conta) e espera ~1,2 s
após o último check. No último treino da semana 6 ele pede confirmação do ciclo.

### Alongamento voltou pausado

Se o Android encerrou o processo, o app restaura o rascunho salvo (até 12 h).
Abra a aba **Alongar** e toque em **Continuar**. O rascunho é descartado ao
concluir, ao sair pelo botão de fechar ou ao importar/restaurar um backup.

### Treino/alongamento preso como “em andamento”

Sessões de treino e alongamento com mais de 24 h são fechadas como `partial` na
próxima abertura. Antes disso, o app tenta retomar. Para descartar um treino
ativo, use o **X** e confirme “Sair” (o progresso não salvo é perdido).

## Backup na nuvem

- **Testar** usa `/v1/health` e o `HEAD` do backup. `401` significa token
  diferente do secret `SYNC_TOKEN`; `404` significa que ainda não há envio.
- Falhas de rede e 5xx são repetidas até 3 vezes com backoff. `429` pede
  espera; `413` indica JSON acima de 30 MB.
- **Versões anteriores** lista as 8 últimas. Restaurar cria
  `filesDir/backup-antes-de-restaurar.json` antes de importar.
- Conflito (nuvem com SHA diferente do último sync) nunca sobrescreve sozinho:
  restaure a versão desejada ou use “Enviar mesmo assim”.
- O Worker não lista backups de outros IDs: `backupId` + token são a chave.

## Diagnóstico

- `Diagnostics` guarda as últimas 200 linhas em `filesDir/diagnostics.log`.
- A tela de Saúde dos dados mostra contagens, mídia/instruções ausentes e o log,
  com exportação em texto.
- Falhas de ações da UI agora aparecem como snackbar e entram no log
  (`[ui_action]`), sem derrubar o app.
- Não há telemetria remota: nada sai do aparelho sem você enviar o backup.
