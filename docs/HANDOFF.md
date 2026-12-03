# Handoff

## Estado atual

P0, P1, P2 e P3 concluídos e compilando (`./gradlew assembleDebug`). Versão 1.5.0 (versionCode 6) instalada no aparelho via adb. Nenhum teste instrumentado ou emulador foi executado; a validação foi de compilação e instalação.

## P3 entregue (1.5.0)

1. Notificação de descanso com cronômetro do sistema (zero updates/seg), auto-cancel ao concluir, remoção ao sair do treino; toque abre o app e cai no treino ativo.
2. Retomada de treino: `GymRepository.activeWorkout()` + `MainViewModel.buildRestoredWorkout`; `closeStaleSessions` só fecha sessões com mais de 24 h; `ForjaApp` auto-navega HOME → WORKOUT quando há sessão restaurada.
3. Mídia: `ExerciseMedia.imageModel` = arquivo baixado → URL; `ExerciseThumbFor` clicável abre `ExerciseMediaDialog` (vídeo em loop + instruções); `ExerciseImages.kt` e `drawable-nodpi/ex_*.png` removidos.
4. 39 exercícios locais receberam mídia de equivalentes BeFit (`mediaAliasOf` no JSON); reconciliação do catálogo preenche mídia ausente em bancos já existentes. Rodar download de mídia de novo em Ajustes para baixar os novos arquivos.
5. Alongamento: `StretchMedia.match` (regras EN → exercício do catálogo), demo na biblioteca e na sessão; bip por posição no ViewModel. Este mapeamento será removido na migração para o catálogo real do Bend (`docs/BEND_MIGRATION.md`).

## O que foi entregue

1. Catálogo offline com 295 exercícios em `app/src/main/assets/exercises/exercises.json` (248 BeFit + 57 locais; 57 elegíveis ao plano).
2. Room schema v3 com migrações 1 → 2 e 2 → 3, favoritos, perfil e tabelas de alongamento.
3. Biblioteca, detalhe, favoritos, busca e filtros.
4. Registro por série com carga, reps/tempo, tipo, RPE e observações.
5. Timer de descanso configurável em serviço de primeiro plano.
6. Histórico detalhado e tela de progresso com PRs e volume semanal.
7. Backup/restauração JSON.
9. Download offline de mídia via WorkManager.
10. Correção de conclusão indevida de treino sem séries.
11. Onboarding com perfil (objetivo, nível, dias, equipamentos, lesões etc.); plano gerado por equipamento/nível/objetivo. Linha de objetivos com scroll horizontal.
12. Editor de plano: séries/reps/descanso por exercício, trocar, remover e adicionar exercícios.
13. Evolução por exercício: melhor carga, 1RM estimado (Epley), volume, gráfico por sessão e séries recentes.
14. **P2 — Alongamento (Bend):** 257 alongamentos + 100 rotinas PT-BR em `assets/stretches/stretches.json`; aba "Alongar" com filtros por área, busca, detalhes, sessões recentes e streak; player com countdown por posição, pausa/anterior/pular; suporte a rotinas personalizadas no repositório.
15. **P2 — CSV:** exportação de treinos (por série) e alongamentos em Ajustes, separador `;`.
16. **P2 — Widget:** `widget/ForjaWidgetProvider.kt` (RemoteViews, sem Glance) abre o app com `MainActivity.EXTRA_START_WORKOUT`; `ForjaApp(autoStartWorkout)` inicia o próximo treino após o load.

## Pontos de atenção

- **Renomeação (1.2.0):** o app passou a ser **Forja** com `applicationId` `com.pessoal.forja`. Instalar por cima do antigo não funciona; exporte o backup no app antigo, desinstale, instale o novo e importe.
- **Migração:** validar em aparelho com banco v1 real. A migração assume o schema v1 do commit inicial. Testar: abrir app antigo, criar treino, atualizar APK, abrir.
- **Índice único de slug:** o catálogo local pode ter nomes duplicados no banco antigo. A reconciliação evita conflito mantendo o slug `legacy-<id>`, mas o exercício duplicado continua visível na biblioteca.
- **Mídia:** o download depende dos servidores do BeFit. Se as URLs expirarem, o app continua funcional com ilustrações locais e placeholders.
- **Notificações:** a permissão `POST_NOTIFICATIONS` é solicitada na primeira abertura (Android 13+). Se negada, o timer ainda funciona, mas sem notificação visível.
- **Serviço em primeiro plano:** usa `specialUse`; a Play Store exigiria justificativa, mas o app é pessoal.
- **Backup:** a importação substitui todos os dados; a UI pede confirmação antes.
- **Alongamentos (Bend):** conteúdo proprietário, apenas uso pessoal local; não redistribuir. A extração de 2026-12-03 recuperou 257 textos PT-BR/EN, 199 ilustrações, 197 vídeos e 100 rotinas reais com ordem e duração por passo. O catálogo candidato está em `tools/bend_data/catalog_v2.json`; a mídia fica em `tools/bend_data/media/` (fora do Git). O app ainda usa o catálogo antigo e as heurísticas de `StretchMedia`; a substituição está planejada em `docs/BEND_MIGRATION.md`. O timer de alongamento roda no ViewModel (para se o processo morrer), diferente do timer de descanso que usa serviço.
- **Widget:** não mostra o título do próximo treino (texto estático); atualização dinâmica ficaria para iteração futura.

## Próximos passos sugeridos

Ver `docs/ROADMAP.md` e a revisão em `docs/ROADMAP_REVIEW.md`. Prioridade imediata: P4.1 a P4.3; em seguida, a migração dos alongamentos descrita em `docs/BEND_MIGRATION.md`.

## Comandos úteis

```bash
./gradlew assembleDebug
./gradlew clean assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Arquivos-chave

- `MainViewModel.kt`: todo o estado de UI e ações.
- `data/GymRepository.kt`: regras de negócio.
- `data/ExerciseCatalog.kt`: carga e reconciliação do catálogo.
- `data/AppDatabase.kt`: schema e migração.
- `service/RestTimerService.kt`: timer em background.
- `ui/WorkoutScreen.kt`: registro de séries.
