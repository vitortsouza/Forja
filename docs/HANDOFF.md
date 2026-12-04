# Handoff

## Estado atual

Versão 1.6.1 (`versionCode = 8`, `versionName = "1.6.1"`) concluída em 2026-12-04. As fases P4.1 a P6 e o hotfix 1.6.1 estão implementados. O APK debug foi gerado com sucesso.

Banco Room na versão 6, com migrações encadeadas de v1 até v6. O catálogo de alongamentos usa a versão 2 e é atualizado por comparação de versão mesmo em instalações antigas.

## Hotfix 1.6.1 concluído

Detalhes completos em `docs/HOTFIX_1_6_1.md`.

Correções aplicadas:

1. A sessão de alongamento mantém os controles fixos; o conteúdo central rola e os textos longos usam resumo com acesso ao diálogo completo.
2. `ExerciseVideoPlayer` atualiza a `PlayerView` quando a URI muda, libera o player anterior e usa a ilustração quando a mídia falha.
3. Salvar o perfil em Ajustes regenera o plano após confirmação. O gerador usa somente equipamentos marcados e trata seleção vazia como peso corporal.
4. Treino Rápido é restaurado após reabrir o app.
5. Séries extras são persistidas em `set_records` e restauradas.

A validação automatizada passou. A validação manual em aparelho ainda deve cobrir os cenários de mídia, tela pequena, regeneração e restauração.

## Ciclo 1.7 em andamento

Plano completo em `docs/PLANO_MIDIAS_E_TREINOS.md`.

Concluído nesta etapa:

1. Inventário de mídias em `docs/inventario_midias.csv`, com 552 linhas: 295 exercícios e 257 alongamentos. Script em `tools/export_media_inventory.py`.
2. Vídeos do par `Cachorro olhando para cima/baixo` trocados no código-fonte. As imagens já estavam corretas.
3. Template de correções em `docs/correcoes_midias.csv`.

Situação atual:

- Nenhum APK novo foi gerado.
- O APK 1.6.1 instalado ainda mostra os vídeos antigos do par cachorro.
- O gerador de planos e o aquecimento ainda não foram alterados.
- A próxima etapa depende da validação do CSV pelo usuário.

Depois da validação do CSV:

1. Aplicar as correções de mídia.
2. Ampliar o conjunto de exercícios elegíveis e corrigir a semântica de nível.
3. Refatorar `PlanGenerator` para variar divisão, exercícios, volume e descanso por nível, objetivo e quantidade de dias.
4. Implementar aquecimento obrigatório do primeiro exercício com `warmupSets` e migração do Room para a versão 7.
5. Executar testes, lint, build, gerar APK, atualizar documentação e criar backup.

## Verificação executada

- `./gradlew testDebugUnitTest`: BUILD SUCCESSFUL, 5 testes do gerador de plano.
- `./gradlew lintDebug`: BUILD SUCCESSFUL, sem erros bloqueantes.
- `./gradlew assembleDebug`: BUILD SUCCESSFUL.
- Testes instrumentados ainda não existem.
- APK final: `app/build/outputs/apk/debug/app-debug.apk`.
- Tamanho: 52.345.345 bytes.
- SHA-256: `32e66a07d7005c1e2ab3dfe283da6425bae655a97619ca801f6e5b9d03295346`.
- `unzip -t`: sem erros.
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

Instale o APK 1.6.1 por cima da instalação antiga. As migrações do Room sobem de v1 até v6 e o catálogo de alongamentos é atualizado automaticamente pelo campo `version`. Esta atualização não exige limpar dados.

Se o catálogo de alongamentos continuar vazio ou antigo, exporte um backup se quiser preservar dados e depois use **Configurações do Android > Apps > Forja > Armazenamento > Limpar dados**, abrindo o app em seguida. Como alternativa, desinstale e reinstale o APK.

## Pontos de atenção

- A validação manual da 1.6.1 ainda está pendente para a rotina Acorda, telas pequenas, regeneração do plano e restauração de Treino Rápido.
- O ciclo 1.7 está em andamento; consulte `docs/PLANO_MIDIAS_E_TREINOS.md` antes de alterar o gerador ou o aquecimento.
- O par de vídeos do cachorro está corrigido no código-fonte, mas a pasta `app/src/main/assets/stretches/media/` está no `.gitignore`; a correção existe no diretório local e no backup, não no commit do Git.
- O par de vídeos do cachorro ainda não está no APK 1.6.1 instalado.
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
