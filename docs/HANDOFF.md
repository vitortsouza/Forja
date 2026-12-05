# Handoff

## Estado atual

Versão 1.9.0 (`versionCode = 12`, `versionName = "1.9.0"`) concluída em 2026-12-05. Inclui os 17 itens da auditoria técnica (1.8.0) mais backup na nuvem (Worker + R2), provisionado e testado na conta Cloudflare. O APK debug foi gerado com sucesso.

Banco Room na versão 7, com migrações encadeadas de v1 até v7. O catálogo de alongamentos usa a versão 2 e é atualizado por comparação de versão mesmo em instalações antigas.

## Pendências conhecidas (pós-1.8.0)

1. Backup em nuvem: implementado no app 1.9.0 e provisionado/testado na conta Cloudflare (Worker `forja-backup`, bucket `forja-backups`, secret `SYNC_TOKEN`). Envio e restauração verificados em aparelho; guia em `cloud/README.md`.
2. Extrações restantes: `WorkoutSessionManager` e `StretchSessionManager` seguem no `MainViewModel`; só `CatalogSync` e `DaySummary` foram extraídos.
3. Timer de alongamento ainda vive no ViewModel; morte do processo encerra a sessão (o serviço só publica notificação). O treino já restaura.
4. Estado do download de mídia é em memória; após reiniciar, a UI pode não refletir arquivos já baixados. Limpeza de `.part` existe no fluxo, mas não na abertura.
5. `allowBackup` ainda não tem `dataExtractionRules` explícitas; decidir se o banco entra no backup do Android.
6. Release sem assinatura/minify configurados; só APK debug é gerado.
7. Teste de migração compila, mas não roda em CI (sem emulador); cobertura de repositório ainda é majoritariamente por regras puras.
8. Preservar o plano no ciclo reaproveita o plano inteiro (sem variar exercícios); avaliar merge com o plano gerado em uma fase futura.
9. Textos continuam no código Kotlin (decisão PT-BR registrada) e restam avisos de depreciação do Compose/Android.
10. Mídia e textos derivados de BeFit/Bend seguem para uso pessoal, sem redistribuição.

## Auditoria 1.8.0 concluída

Os 17 itens do relatório de auditoria foram aplicados em três blocos, com commit por item e testes unitários ao final de cada bloco:

1. Críticos: recuperação de inicialização, restauração de navegação, backup v4 completo, verificação de mídia e sessões órfãs/download.
2. Curto prazo: regras de semana/aquecimento, DST, gating de catálogo, UI/UX, equipamentos/lesões, testes e toolchain/target 35 com CI.
3. Evolução: `CatalogSync` e `DaySummary` unificados, código morto removido, decisão PT-BR, progressão de carga, backup automático SAF, preservação do plano no ciclo e diagnóstico/saúde dos dados.

Validação manual pendente em aparelho: ciclo completo de 6 semanas, backup automático em pasta SAF, sugestão de progressão, tela de saúde dos dados e Android 15.

## Hotfix 1.7.1 concluído

1. `PlanGenerator` passou a usar `durationMinutes`. O orçamento corta acessórios e séries quando o tempo é curto e adiciona acessórios e séries quando o tempo é longo.
2. `DaySummary.estimatedMinutes` usa 40 segundos por série, descanso configurado e aquecimento. A estimativa antiga contava 2 minutos por série e inflava o total.
3. O editor de plano recebe `days` e `onSelectDay`, exibe chips de todos os dias do ciclo e a estimativa de duração do dia aberto.
4. O botão do dashboard passou a "Ver e editar plano completo".

## Hotfix 1.6.1 concluído

Detalhes completos em `docs/HOTFIX_1_6_1.md`.

Correções aplicadas:

1. A sessão de alongamento mantém os controles fixos; o conteúdo central rola e os textos longos usam resumo com acesso ao diálogo completo.
2. `ExerciseVideoPlayer` atualiza a `PlayerView` quando a URI muda, libera o player anterior e usa a ilustração quando a mídia falha.
3. Salvar o perfil em Ajustes regenera o plano após confirmação. O gerador usa somente equipamentos marcados e trata seleção vazia como peso corporal.
4. Treino Rápido é restaurado após reabrir o app.
5. Séries extras são persistidas em `set_records` e restauradas.

A validação automatizada passou. A validação manual em aparelho ainda deve cobrir os cenários de mídia, tela pequena, regeneração e restauração.

## Ciclo 1.7 concluído

Plano completo em `docs/PLANO_MIDIAS_E_TREINOS.md`.

Entregue nesta etapa:

1. Inventário de mídias em `docs/inventario_midias.csv`, com 552 linhas: 295 exercícios e 257 alongamentos. Script em `tools/export_media_inventory.py`.
2. Vídeos do par `Cachorro olhando para cima/baixo` trocados no código-fonte. As imagens já estavam corretas.
3. Template de correções em `docs/correcoes_midias.csv`.
4. `PlanGenerator` reescrito com divisões por objetivo, nível e 3 a 6 dias. O gerador usa os 295 exercícios e mantém o filtro estrito de equipamentos.
5. Aquecimento obrigatório do primeiro exercício implementado com `warmupSets`, Room v7, numeração 1 para aquecimento e 2..(séries+1) para trabalho.
6. Aquecimento excluído de volume, recordes e 1RM, mas presente no histórico e no progresso de séries. Treino Rápido também recebe aquecimento.
7. Selo de aquecimento no editor de plano e campo `warmupSets` no backup JSON.

## Verificação executada

- `./gradlew testDebugUnitTest`: BUILD SUCCESSFUL, 9 testes do gerador de plano.
- `./gradlew lintDebug`: BUILD SUCCESSFUL, sem erros bloqueantes.
- `./gradlew assembleDebug`: BUILD SUCCESSFUL.
- Testes instrumentados ainda não existem.
- APK final: `app/build/outputs/apk/debug/app-debug.apk`.
- Tamanho: 52.190.708 bytes.
- SHA-256: `d9d84a942ae7daf1a007a9c16f2908341616481480b083114d8df2ec1cc95274`.
- O APK contém 396 arquivos em `assets/stretches/media/`, totalizando 31.255.739 bytes não comprimidos.
- Validação manual em aparelho ainda pendente para os cenários listados em `docs/HOTFIX_1_6_1.md`.

## P4 entregue

1. Notificação de descanso com ID único, cronômetro do sistema, auto-fechamento em 30 segundos, substituição e cancelamento corretos.
2. Navegação inferior com 5 abas; progresso e histórico foram unificados em uma única aba de progresso.
3. Troca de exercício prioriza mesmo `muscleGroup` e `bodyPart` antes de outras opções.
4. Migração dos alongamentos para o catálogo real do Bend: 257 alongamentos, 100 rotinas e 1.239 passos. O catálogo novo tem versão 2, usa upsert por versão e remove itens embutidos ausentes, preservando rotinas personalizadas. A mídia foi embarcada no APK e o mapeamento difuso antigo foi removido.

## P5 entregue

1. Seis dias por semana: dia F `Pernas e Core`, `coerceIn(3, 6)` no gerador e chips 3 a 6 no onboarding.
2. Série extra durante o treino: botão `+ Série` anexa uma série copiando carga e repetições da última, persistindo um placeholder em `set_records`.
3. Cardio: tabela `cardio_sessions` (Room v5), CRUD, edição, exclusão, CSV, backup, tela dedicada, atalho no dashboard e resumo no progresso.
4. Lembretes semanais: campos no `app_state` (Room v6), agendamento com WorkManager por dia da semana, worker com canal próprio, reagendamento após boot, troca de pacote, mudança de horário e fuso, e UI em Ajustes com dias e horários.

## P6 entregue

1. Treino rápido avulso: seleção de exercícios da biblioteca, sessão com `dayId = -1`, séries padrão/preenchidas, finalização separada sem exigir dia do plano e restauração após reabrir o app.
2. Treino manual retroativo: registro com data, título e duração na tela de progresso.
3. Widget dinâmico: mostra `PRÓXIMO TREINO` com letra e título do próximo dia, ou `CICLO CONCLUÍDO`; é atualizado após treinos e importações.
4. Rotinas de alongamento personalizadas: criação com título, busca, seleção múltipla e duração, além de exclusão de rotinas personalizadas.
5. Serviço de primeiro plano para o timer de alongamento (`specialUse`), iniciado e encerrado pela sessão.
6. Estatísticas unificadas: streak diário combinando treino, cardio e alongamento, minutos totais, minutos da semana, média por treino e gráfico de tempo por dia.

## Instalação e atualização

Instale o APK 1.7.1 por cima da instalação antiga. As migrações do Room sobem de v1 até v7 e o catálogo de alongamentos é atualizado automaticamente pelo campo `version`. Esta atualização não exige limpar dados.

Se o catálogo de alongamentos continuar vazio ou antigo, exporte um backup se quiser preservar dados e depois use **Configurações do Android > Apps > Forja > Armazenamento > Limpar dados**, abrindo o app em seguida. Como alternativa, desinstale e reinstale o APK.

## Pontos de atenção

- A validação manual da 1.7.1 ainda está pendente para a rotina Acorda, telas pequenas, regeneração do plano e restauração de Treino Rápido.
- O gerador usa todo o catálogo e mantém o filtro estrito de equipamentos. Não reintroduza `isPlanEligible` como fonte única do plano.
- O aquecimento usa `setType = "aquecimento"` e `warmupSets` no plano. As consultas de volume, PRs e 1RM excluem esse tipo; a contagem de séries e o histórico mantêm.
- O par de vídeos do cachorro está corrigido no código-fonte, mas a pasta `app/src/main/assets/stretches/media/` está no `.gitignore`; a correção existe no diretório local e no backup, não no commit do Git.
- O APK 1.7.1 já contém os vídeos corrigidos do par cachorro.
- Ao concluir a semana 6, o app gera um plano novo automaticamente para o ciclo seguinte. As edições manuais do plano anterior não são preservadas. Uma confirmação antes da troca e a preservação de personalizações ficam como melhoria futura.
- `GymRepository.activeWorkout()` reconstrói Treino Rápido a partir de `set_records`; não volte a exigir um dia do plano para sessões com `planDayId <= 0`.
- Testes instrumentados ainda não existem; os testes atuais cobrem apenas o gerador de plano.
- O conteúdo do Bend é de uso pessoal e não deve ser redistribuído.
- A mídia dos alongamentos está embarcada; os arquivos fonte permanecem fora do Git em `tools/bend_data/`.
- Os dois alongamentos sem vídeo público usam a ilustração correspondente.
- O download opcional da mídia da biblioteca de força continua dependendo das URLs originais.
- Permissão de notificação é necessária para lembretes e para a notificação de descanso em Android 13+.
- A importação de backup substitui os dados e pede confirmação na UI.
- O serviço de primeiro plano usa `specialUse`; aceitável para app pessoal, mas exigiria justificativa em publicação na Play Store.

## Comandos úteis

```bash
./gradlew compileDebugKotlin
./gradlew testDebugUnitTest assembleDebug
./gradlew lintDebug
./gradlew clean assembleDebug
```

APK gerado: `app/build/outputs/apk/debug/app-debug.apk`.

## Arquivos-chave

- `MainViewModel.kt`: estado de UI, treino ativo e rápido, timers, lembretes, cardio, alongamento e estatísticas.
- `data/GymRepository.kt`: regras de negócio, progresso unificado, sessões manuais/rápidas e lembretes.
- `data/AppDatabase.kt`: Room v6 e migrações.
- `data/StretchCatalog.kt`: catálogo de alongamentos com controle de versão.
- `data/PlanGenerator.kt`: geração de plano com 3 a 6 dias.
- `reminder/`: agendador, worker e receptor de reagendamento.
- `service/RestTimerService.kt` e `service/StretchTimerService.kt`: timers em primeiro plano.
- `widget/ForjaWidgetProvider.kt`: widget dinâmico.
- `ui/WorkoutScreen.kt`, `ui/QuickWorkoutScreen.kt`, `ui/ProgressScreen.kt`, `ui/CardioScreen.kt`, `ui/StretchHomeScreen.kt`, `ui/SettingsScreen.kt`: telas alteradas nas fases finais.
