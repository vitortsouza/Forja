# Handoff

## Estado atual

Versão 1.6.0 (`versionCode = 7`, `versionName = "1.6.0"`) concluída em 2026-12-03. Todas as fases P4.1 a P6 do `docs/ROADMAP.md` foram implementadas e o APK debug foi gerado com sucesso.

Banco Room na versão 6, com migrações encadeadas de v1 até v6. O catálogo de alongamentos usa a versão 2 e é atualizado por comparação de versão mesmo em instalações antigas.

## Próxima sessão: hotfix 1.6.1

**Começar por `docs/HOTFIX_1_6_1.md`.** Esse arquivo contém causas confirmadas, arquivos afetados, critérios de aceite, testes e sequência de entrega.

Após limpeza de dados e reinstalação da 1.6.0, o usuário confirmou três defeitos de código:

1. Textos longos empurram os controles da sessão de alongamento para fora da tela.
2. O vídeo fica preso no primeiro exercício da rotina Acorda porque a `PlayerView` não recebe o novo player quando a URI muda.
3. A edição do perfil em Ajustes salva sem regenerar o plano; os fallbacks do gerador também podem readmitir equipamentos desmarcados.

Nenhuma correção desse plano foi iniciada. Não limpar dados novamente e não alterar o catálogo Bend para esses defeitos. Há ainda uma dívida registrada para restaurar Treino Rápido após reabrir o app.

## Verificação executada

- `./gradlew testDebugUnitTest assembleDebug`: BUILD SUCCESSFUL, 40 tasks.
- `./gradlew lintDebug`: BUILD SUCCESSFUL, apenas 20 avisos (API alvo antiga, versões de dependências, atributos de widget em API 31+, strings hardcoded do widget e recursos não usados). Os 5 erros iniciais de `UnsafeOptInUsageError` em `ui/Components.kt` foram corrigidos com `@androidx.annotation.OptIn(UnstableApi::class)`.
- Não existem testes unitários ou instrumentados (`app/src/test` e `app/src/androidTest` sem fontes).
- APK final: `app/build/outputs/apk/debug/app-debug.apk`.
- Tamanho: 52.581.872 bytes.
- SHA-256: `e30a7103eafdc061799c1569d62e06587cba8cc716929b96f49086280ccc36da`.
- `unzip -t`: sem erros.
- O APK contém 396 arquivos em `assets/stretches/media/`, totalizando 31.255.739 bytes não comprimidos.

## P4 entregue

1. Notificação de descanso com ID único, cronômetro do sistema, auto-fechamento em 30 segundos, substituição e cancelamento corretos.
2. Navegação inferior com 5 abas; progresso e histórico foram unificados em uma única aba de progresso.
3. Troca de exercício prioriza mesmo `muscleGroup` e `bodyPart` antes de outras opções.
4. Migração dos alongamentos para o catálogo real do Bend: 257 alongamentos, 100 rotinas e 1.239 passos. O catálogo novo tem versão 2, usa upsert por versão e remove itens embutidos ausentes, preservando rotinas personalizadas. A mídia foi embarcada no APK e o mapeamento difuso antigo foi removido.

## P5 entregue

1. Seis dias por semana: dia F `Pernas e Core`, `coerceIn(3, 6)` no gerador e chips 3 a 6 no onboarding.
2. Série extra durante o treino: botão `+ Série` anexa uma série copiando carga e repetições da última.
3. Cardio: tabela `cardio_sessions` (Room v5), CRUD, edição, exclusão, CSV, backup, tela dedicada, atalho no dashboard e resumo no progresso.
4. Lembretes semanais: campos no `app_state` (Room v6), agendamento com WorkManager por dia da semana, worker com canal próprio, reagendamento após boot, troca de pacote, mudança de horário e fuso, e UI em Ajustes com dias e horários.

## P6 entregue

1. Treino rápido avulso: seleção de exercícios da biblioteca, sessão com `dayId = -1`, séries padrão/preenchidas e finalização separada sem exigir dia do plano.
2. Treino manual retroativo: registro com data, título e duração na tela de progresso.
3. Widget dinâmico: mostra `PRÓXIMO TREINO` com letra e título do próximo dia, ou `CICLO CONCLUÍDO`; é atualizado após treinos e importações.
4. Rotinas de alongamento personalizadas: criação com título, busca, seleção múltipla e duração, além de exclusão de rotinas personalizadas.
5. Serviço de primeiro plano para o timer de alongamento (`specialUse`), iniciado e encerrado pela sessão.
6. Estatísticas unificadas: streak diário combinando treino, cardio e alongamento, minutos totais, minutos da semana, média por treino e gráfico de tempo por dia.

## Instalação e atualização

Instale o APK 1.6.0 por cima da instalação antiga. As migrações do Room sobem de v1 até v6 e o catálogo de alongamentos é atualizado automaticamente pelo campo `version`.

Se o catálogo de alongamentos continuar vazio ou antigo, exporte um backup se quiser preservar dados e depois use **Configurações do Android > Apps > Forja > Armazenamento > Limpar dados**, abrindo o app em seguida. Como alternativa, desinstale e reinstale o APK.

## Pontos de atenção

- A versão 1.6.0 possui defeitos conhecidos na sessão de alongamento, na troca de vídeos e na regeneração do plano; consulte `docs/HOTFIX_1_6_1.md` antes de alterar código.
- `GymRepository.activeWorkout()` depende de um dia do plano e não restaura Treino Rápido com `planDayId = 0`.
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
