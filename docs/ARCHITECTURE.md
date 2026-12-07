# Arquitetura

## Visão geral

App Android nativo em Kotlin + Jetpack Compose, sem backend. Persistência local com Room/SQLite. A rede é usada apenas para o download opcional de mídia da biblioteca de força; os textos e a mídia dos alongamentos estão embarcados.

```
UI (Compose) → MainViewModel → GymRepository → Room DAOs
                     └── StretchSessionController → StretchTimerService
                                      ├── ExerciseCatalog (assets JSON)
                                      ├── StretchCatalog (assets JSON + mídia embarcada)
                                      ├── PlanGenerator
                                      ├── BackupManager (JSON)
                                      ├── MediaDownloadWorker (WorkManager)
                                      ├── ReminderScheduler (WorkManager)
                                      └── ForjaWidgetProvider (RemoteViews)
```

## Camadas

### `ui/`

- `ForjaApp.kt`: navegação por estado (`AppScreen`), 5 abas inferiores, back handlers e rotas especiais.
- `DashboardScreen.kt`: semana atual, próximo treino, treino rápido e atalho de cardio.
- `WorkoutScreen.kt`: treino ativo com séries, tipo, carga, repetições/tempo, descanso e botão `+ Série`.
- `QuickWorkoutScreen.kt`: seleção de exercícios para sessão avulsa.
- `ExerciseLibraryScreen.kt` e `ExerciseDetailScreen.kt`: biblioteca, favoritos e mídia.
- `ProgressScreen.kt`: progresso, histórico, cardio agregado, treino manual, streak e tempo por dia.
- `CardioScreen.kt`: criação, edição e exclusão de sessões de cardio.
- `SettingsScreen.kt`: descanso padrão, lembretes semanais, download offline, backup e edição de perfil.
- `OnboardingScreen.kt`: objetivo, nível, 3 a 6 dias por semana, equipamentos, foco e lesões.
- `PlanEditorScreen.kt`: edição do treino e seletor de exercícios com prioridade por grupo muscular.
- `StretchHomeScreen.kt`: rotinas do Bend e personalizadas, criação/exclusão de rotinas e biblioteca.
- `StretchSessionScreen.kt`: sessão com duração por passo e mídia do catálogo.
- `Components.kt`: componentes compartilhados, players de vídeo e diálogos de mídia.

### `MainViewModel`

Estado único `AppUiState` (StateFlow), definido em `UiModels.kt`, com dashboard, treino ativo, descanso, biblioteca, favoritos, progresso, ajustes, cardio, alongamentos, sessões, resumo e download.

Responsabilidades principais:

- Iniciar, restaurar e finalizar sessões do plano.
- Iniciar e finalizar treino rápido avulso (`dayId = -1`).
- Adicionar séries extras, salvar/remover séries e controlar timers.
- Encerrar automaticamente o treino (preferência em `AppPreferences`) e montar o resumo da sessão.
- Registrar treino manual e sessões de cardio.
- Delegar o alongamento ao `StretchSessionController` e criar/excluir rotinas personalizadas.
- Aplicar configurações de lembretes e atualizar o widget.

Todas as ações passam por `launchSafe`, que registra falhas no `Diagnostics` e mostra uma mensagem em vez de derrubar o processo.

### `StretchSessionController`

Dono do ciclo de vida da rotina de alongamento: timer ancorado em `SystemClock.elapsedRealtime()` (sem drift), pausa de 5 s com prévia do próximo passo, pausa/retomada, rascunho em `SharedPreferences` (`StretchSessionStore`) e resumo ao concluir. O rascunho é retomado por até 12 h após morte do processo e descartado na importação de backup.

### `data/`

- `Entities.kt`: entidades Room e projeções de consulta.
- `Daos.kt`: consultas de exercícios, plano, sessões, cardio e alongamentos.
- `AppDatabase.kt`: versão 6, singleton e migrações encadeadas `MIGRATION_1_2` a `MIGRATION_5_6`.
- `ExerciseCatalog.kt`: carga e reconciliação da biblioteca de força.
- `StretchCatalog.kt`: catálogo de alongamentos com `stretch_catalog.version`; faz upsert quando a versão muda e remove itens embutidos obsoletos.
- `PlanGenerator.kt`: gera plano por perfil e ciclo com 3 a 6 dias.
- `GymRepository.kt`: regras de negócio, progresso unificado, sessões manuais/rápidas e lembretes.
- `BackupManager.kt`: exportação/importação JSON versionada, incluindo cardio e configurações de lembretes.

### `media/`

- `ExerciseMedia.kt`: resolve arquivo baixado ou URL para a biblioteca de força.
- `StretchMedia.kt`: resolve imagens e vídeos de `assets/stretches/media/` pelos campos `imageAsset` e `videoAsset`.
- `MediaDownloadWorker.kt`: download opcional da mídia de força com `MediaDownloadState`.

### `reminder/`

- `ReminderScheduler.kt`: agenda um trabalho único por dia da semana com WorkManager e reagenda a próxima ocorrência.
- `ReminderWorker.kt`: publica a notificação no canal `workout_reminders` e agenda a semana seguinte.
- `ReminderRescheduleReceiver.kt`: reagenda após boot, substituição do pacote, mudança de horário ou fuso.

### `service/`

- `RestTimerService.kt`: timer de descanso em primeiro plano com cronômetro do sistema, ação de pular e auto-fechamento.
- `StretchTimerService.kt`: notificação persistente durante a sessão de alongamento.

### `widget/`

- `ForjaWidgetProvider.kt`: `RemoteViews` com `goAsync`; mostra o próximo treino ou ciclo concluído e abre o app com `EXTRA_START_WORKOUT`.

## Banco de dados (schema v7)

| Tabela | Função |
| --- | --- |
| `exercises` | Catálogo de força, mídia, instruções e elegibilidade ao plano. |
| `plan_days` | Dias do ciclo (A–F), semana e descanso. |
| `plan_exercises` | Exercícios do dia com séries, repetições e descanso. |
| `app_state` | Semana, ciclo, descanso padrão, unidade, onboarding e lembretes. |
| `workout_sessions` | Sessões do plano, rápidas e manuais com status e timestamps. |
| `set_records` | Séries com carga, reps, RPE, tipo e timestamp. |
| `cardio_sessions` | Atividade, data, duração, distância, inclinação, calorias e notas. |
| `favorite_exercises` | IDs favoritados. |
| `user_profile` | Perfil e preferências do onboarding. |
| `stretches` | 257 alongamentos com instruções, IDs do Bend e caminhos de mídia. |
| `stretch_routines` | 100 rotinas embutidas e personalizadas; `stepsJson` preserva ordem e duração por passo. |
| `stretch_sessions` | Sessões de alongamento com status, timestamps e progresso. |

Migrações:

- 1 → 2: colunas com defaults, índices e tabelas novas.
- 2 → 3: tabelas de alongamento.
- 3 → 4: campos do catálogo Bend (`instructions`, `bendId`, `imageAsset`, `videoAsset`, `stepsJson`).
- 4 → 5: tabela `cardio_sessions`.
- 5 → 6: campos de lembretes em `app_state`.
- 6 → 7: coluna `warmupSets` em `plan_exercises`.

## Alongamento

- `stretches.json` é o catálogo versão 2 com 257 exercícios, 100 rotinas e 1.239 passos reais.
- A mídia embarcada contém 199 PNG e 197 MP4; dois exercícios sem vídeo usam a ilustração.
- `StretchCatalog.ensureLoaded` compara versões e atualiza instalações antigas sem depender de banco vazio.
- Rotinas personalizadas usam `stepsJson`; a leitura tem fallback para `stretchIds` e `holdSeconds`.
- Entre posições há uma pausa de 5 s; a tela já mostra o próximo alongamento e permite começar antes.
- Pular não incrementa o contador de concluídos: a sessão só vira `completed` ao fazer todos os passos.
- O andamento é salvo em `StretchSessionStore` a cada troca de passo/pausa e restaurado pausado na próxima abertura.
- O fim da rotina volta para a lista, mostra o resumo e nunca deixa a tela vazia.
- O conteúdo do Bend é para uso pessoal local e não deve ser redistribuído.

Na 1.6.1, a sessão mantém os controles fora da área rolável e limita o texto exibido, com acesso integral pelo diálogo. `ExerciseVideoPlayer` atualiza a `PlayerView` no bloco `update` do `AndroidView`, libera o player anterior e troca para a ilustração em caso de erro. Detalhes em `docs/HOTFIX_1_6_1.md`.

## Geração de plano

`PlanGenerator.build(cycle, exercises, profile)` recebe os 295 exercícios, filtra por equipamento e nível, classifica cada item por padrão de movimento e monta de 3 a 6 dias conforme `daysPerWeek`. Cada objetivo tem um conjunto de templates: hipertrofia usa divisão empurrar/puxar/pernas; força prioriza compostos; emagrecimento monta circuitos com cardio; saúde usa corpo inteiro equilibrado. A rotação por ciclo muda a seleção de exercícios. O descanso padrão substitui o valor genérico de 60 segundos quando aplicável.

A duração média do perfil limita o volume. O gerador estima cada exercício com 40 segundos por série mais o descanso configurado e aplica um orçamento entre 20 e 120 minutos. Para metas curtas, remove acessórios e reduz séries; para metas longas, adiciona acessórios e séries. O primeiro exercício sempre recebe o aquecimento antes do ajuste de tempo.

O primeiro exercício de cada dia recebe `warmupSets = 1`. A série de aquecimento usa número 1, `setType = "aquecimento"`, carga em torno de 40% e 12 repetições. As séries de trabalho usam números 2..(séries+1). O mesmo vale para o Treino Rápido. As consultas de volume, PRs e 1RM excluem `setType = "aquecimento"`; a contagem de séries e o histórico mantêm.

A edição do perfil regenera o plano. O gerador usa apenas exercícios compatíveis com os equipamentos marcados, mapeia os valores granulares restantes (Tríceps Scott, Caixa, Rodinha Abdominal) e trata seleção vazia como peso corporal. `injuriesCsv` evita movimentos de maior risco com fallback para não esvaziar o dia; `focusCsv` prioriza os grupos escolhidos. Ao rolar o ciclo, o plano atual é reaproveitado para preservar os ajustes manuais, com confirmação na tela de treino. O editor de plano preserva `warmupSets` ao alterar séries, repetições ou descanso. O editor recebe a lista completa de dias, permite alternar entre eles por chips e mostra a estimativa de duração de cada dia.

## Inventário de mídias

`docs/inventario_midias.csv` lista 295 exercícios e 257 alongamentos, com pasta, arquivo, caminho, existência e URL quando aplicável. O script `tools/export_media_inventory.py` regenera o arquivo a partir de `exercises.json` e `stretches.json`. A mídia de força é remota e fica em `files/exercise_media` no aparelho; a mídia de alongamento está nos assets do APK.

## Regras de conclusão

- Sessões começam como `in_progress`.
- Cada série salva atualiza `setsCompleted`.
- Sessão do plano exige pelo menos 80% das séries de trabalho (aquecimento não conta); abaixo disso fica `partial`.
- Streak e início de semana usam `DayKeys`, que respeita o calendário local e o horário de verão.
- Treino rápido sem séries é descartado; com séries é concluído.
- Apenas sessões `completed` do plano liberam o dia e avançam a semana.
- Streak diário combina treino concluído, cardio e alongamento concluído no mesmo dia civil.

## Backup e CSV

O backup JSON inclui exercícios, plano, estado, sessões, séries, favoritos, perfil, cardio, rotinas e sessões de alongamento. A importação valida tamanho/versão, substitui dados em transação, reconcilia catálogos e limpa timers/sessão ativa. Há backup automático semanal via SAF (`AutoBackupWorker`) para uma pasta escolhida em Ajustes. O CSV usa `;` e inclui séries, cardio e alongamentos.

Na nuvem, cada `PUT` grava uma versão datada em `backups/<id>/versions/` e atualiza `latest`; o Worker mantém as 8 mais recentes e expõe listagem/download. O cliente repete falhas de rede e 5xx com backoff e Ajustes permite restaurar uma versão anterior (sempre criando uma cópia local antes).

## Diagnóstico

`Diagnostics` mantém as últimas 200 linhas em `filesDir/diagnostics.log`. A tela Saúde dos dados mostra contagens de catálogos/atividade/plano, mídia e instruções ausentes, último backup automático e o log, com exportação em texto. Erros de carregamento, backup automático e exportação são registrados sem telemetria.

## Decisões

- Interface e textos em PT-BR apenas, com strings no código. Internacionalização não é objetivo deste app pessoal; novos textos seguem o mesmo padrão.
- Sem backend, login ou telemetria.
- Catálogos embarcados para funcionamento offline desde o primeiro uso.
- Mídia dos alongamentos embarcada; mídia da biblioteca de força remota com download opcional.
- Timers de descanso e alongamento em serviços dedicados para continuidade em background.
- Lembretes com WorkManager, sem exigir permissão de alarme exato.
- Preferências que não afetam o plano ficam em `SharedPreferences` (`AppPreferences`), sem migração do Room.
- Análise estática com detekt focada em `potential-bugs` e `coroutines`; estilo não bloqueia o build.
