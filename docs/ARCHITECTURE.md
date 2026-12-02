# Arquitetura

## Visão geral

App Android nativo em Kotlin + Jetpack Compose, sem backend. Toda a persistência é local (Room/SQLite). A única rede usada é o download opcional de imagens e vídeos.

```
UI (Compose) → MainViewModel → GymRepository → Room DAOs
                                     ├── ExerciseCatalog (assets JSON)
                                     ├── PlanGenerator
                                     ├── BackupManager (JSON)
                                     └── MediaDownloadWorker (WorkManager)
```

## Camadas

### `ui/`

- `ForjaApp.kt`: navegação por estado (`AppScreen`), barra inferior e roteamento.
- `DashboardScreen.kt`: semana atual, próximo treino, dias concluídos.
- `WorkoutScreen.kt`: treino ativo com cartões por exercício e linhas por série; diálogos de saída/finalização; cartão flutuante do descanso.
- `ExerciseLibraryScreen.kt`: busca, filtros e favoritos.
- `ExerciseDetailScreen.kt`: instruções, dicas, músculos, similares e vídeo.
- `HistoryScreen.kt`: lista de sessões e detalhe por sessão.
- `ProgressScreen.kt`: totais, volume semanal e PRs.
- `SettingsScreen.kt`: descanso padrão, download offline, backup, edição de perfil.
- `OnboardingScreen.kt`: wizard de perfil (objetivo, nível, dias, equipamentos, lesões).
- `PlanEditorScreen.kt`: edição do treino (séries/reps/descanso, trocar, remover, adicionar) e seletor de exercícios.
- `ExerciseStatsScreen.kt`: evolução por exercício, 1RM estimado (Epley), volume e séries recentes.
- `Components.kt`: componentes compartilhados, `ExerciseThumbFor`, `ExerciseVideoPlayer`.

### `MainViewModel`

Estado único `AppUiState` (StateFlow) com dashboard, treino ativo (`WorkoutUi`), descanso (`RestUi`), biblioteca, favoritos, progresso, ajustes, detalhe de sessão e progresso de download.

Responsabilidades:

- Iniciar sessão (`startSession`) e montar séries com valores da última execução.
- Salvar/remover série e iniciar/parar o timer.
- Finalizar sessão e atualizar dashboard.
- Exportar/importar backup.

### `data/`

- `Entities.kt`: entidades Room e projeções (`PlanExerciseRow`, `PersonalRecordRow`, `VolumeWeekRow`).
- `Daos.kt`: consultas de exercícios, favoritos, plano, estado, sessões, séries e perfil.
- `AppDatabase.kt`: versão 2, `MIGRATION_1_2`, singleton.
- `ExerciseCatalog.kt`: lê o JSON de assets, insere/atualiza exercícios e faz backfill de `exerciseId` em séries antigas.
- `PlanGenerator.kt`: gera 6 semanas a partir dos exercícios elegíveis.
- `GymRepository.kt`: orquestra catálogo, plano, sessões, séries, progresso e backup.
- `BackupManager.kt`: exporta/importa JSON versão 2.
- `SeedData.kt`: dados locais originais, mantidos como referência histórica; não é mais usado para popular o banco.

### `media/`

- `ExerciseMedia.kt`: resolve a melhor fonte de imagem (drawable local → arquivo baixado → URL) e vídeo (arquivo → URL).
- `MediaDownloadWorker.kt`: baixa todas as imagens/vídeos para `filesDir/exercise_media` com progresso em `MediaDownloadState`.

### `service/`

- `RestTimerService.kt`: serviço em primeiro plano com contagem baseada em `SystemClock.elapsedRealtime()`, notificação atualizada, ação de pular e alerta sonoro/vibração ao final. Estado exposto por `RestTimerService.state`.

### `widget/`

- `ForjaWidgetProvider.kt`: widget `RemoteViews` com botão que abre `MainActivity` com `EXTRA_START_WORKOUT`; `ForjaApp(autoStartWorkout = true)` chama `vm.startWorkout()` após o carregamento inicial.

## Banco de dados (schema v3)

| Tabela | Função |
| --- | --- |
| `exercises` | Catálogo; `slug` único; mídia; instruções; elegibilidade ao plano. |
| `plan_days` | Dias do ciclo (A–E), semana de agendamento e flag de descanso. |
| `plan_exercises` | Exercícios do dia com séries, repetições e descanso. |
| `app_state` | Semana, ciclo, descanso padrão, unidade, onboarding, dias/semana. |
| `workout_sessions` | Sessões com status `in_progress`, `completed` ou `partial`. |
| `set_records` | Séries com carga, reps, RPE, tipo e timestamp. |
| `favorite_exercises` | IDs favoritados. |
| `user_profile` | Perfil e preferências (onboarding e geração de plano). |
| `stretches` | Catálogo de 257 alongamentos (área, tipo, dicas, modificações). |
| `stretch_routines` | 100 rotinas do Bend + personalizadas (`isCustom`); `stretchIds` em CSV; `holdSeconds` por posição. |
| `stretch_sessions` | Sessões de alongamento com status, timestamps e progresso. |

Migração 1 → 2 adiciona colunas com defaults, cria índices e as tabelas novas. O catálogo é carregado após a migração por `ExerciseCatalog.ensureLoaded`, que casa por `slug` e depois por nome normalizado. Migração 2 → 3 cria as três tabelas de alongamento; `StretchCatalog.ensureLoaded` popula a partir de `assets/stretches/stretches.json` na primeira abertura.

## Alongamento

- `data/StretchCatalog.kt`: lê o JSON e popula `stretches`/`stretch_routines` se vazio.
- `MainViewModel`: `StretchSessionUi` guarda sessão ativa; `stretchJob` faz countdown de 1s no ViewModel (sem serviço). `advanceStretch` avança posição ou conclui; `stretchStreak` conta dias consecutivos com sessão `completed`.
- `ui/StretchHomeScreen.kt`: rotinas por área, biblioteca com busca, diálogo de detalhes, sessões recentes e streak.
- `ui/StretchSessionScreen.kt`: player com anel de progresso, pausa, anterior, pular e concluir.
- `GymRepository.exportCsv`: gera CSV (`;`) com séries de treino e sessões de alongamento via SAF.
- Conteúdo: strings do APK do Bend (EN + pt-rBR) extraídas com `aapt2 dump resources`; `tools/generate_stretches.py` monta o JSON. Composição das rotinas e áreas são heurísticas por nome. Uso pessoal, sem redistribuição.

## Geração de plano

`PlanGenerator.build(cycle, exercises)` usa apenas exercícios com `isPlanEligible = true` (57 locais). Agrupa por `muscleGroup` (Peito, Costas, Pernas, Ombros, Bíceps, Tríceps, Cardio), rotaciona conforme o ciclo e monta 5 dias. `restSeconds` usa o valor do exercício; se for 60, aplica o descanso padrão do `app_state`.

## Regras de conclusão

- Uma sessão começa como `in_progress`.
- Cada série salva atualiza `setsCompleted`.
- Ao finalizar, calcula `durationSeconds` e compara séries feitas com o total do dia.
- `completed` exige pelo menos 80% das séries; caso contrário, `partial`.
- Apenas sessões `completed` liberam o dia e avançam a semana.

## Backup

`BackupManager` exporta JSON com versão 2: exercícios, plano, estado, sessões, séries, favoritos e perfil. A importação roda em transação única: limpa tabelas e reinsere com os IDs originais. Depois, o catálogo é reconciliado.

## Decisões

- Sem backend, sem login, sem telemetria.
- Catálogo embarcado em assets para funcionar offline desde o primeiro uso.
- Mídia remota por padrão (APK leve) com download opcional; o modo "tudo embarcado" fica para a versão final, se necessário.
- Timer em serviço dedicado para sobreviver à troca de tela e ao bloqueio.
