# Roadmap Forja (pós 1.4.0)

Base: análise do BeFit (app.befit, v1.1.40) via adb em 2026-12-02 + feedback do usuário. Nada deste documento foi implementado ainda.

## Achados do BeFit aproveitáveis

- **Registrar cardio separado do treino**: atividade (Caminhada na Esteira, Corrida na Esteira, Bicicleta, Outros), data, duração, distância (km), inclinação (%), calorias. Conta na ofensiva diária. Botão "REGISTRAR CARDIO" também no detalhe do dia do plano.
- **Registrar treino manual** (data retroativa) e **Criar Treino Rápido** (sessão avulsa fora do plano).
- **Lembretes de treino** por dia da semana com horário + "Lembrete Inteligente".
- **Análises**: tempo total na semana, média por treino, tempo por dia, treinos/semana, PRs batidos.
- **Ofensiva Diária** (streak) e Sequência Semanal.
- Tags por exercício no plano: "C/ AQUECIMENTO", "DROPSET".
- Ignorados: Strava, Wear OS, moedas/check-in, anúncios (Forja é offline e pessoal).

## P3 — Correções e mídia (prioridade máxima)

1. **Notificação de descanso** (`RestTimerService.kt`):
   - Hoje: texto atualizado a cada segundo + `setProgress`; fica "travada" em 0:59 e em 0:00 após sair do treino.
   - Usar `setUsesChronometer(true)` + `setChronometerCountDown(true)` + `setWhen`: o sistema desenha a contagem, zero chamadas por segundo (economia de bateria). Remover `setProgress`.
   - Ao concluir: trocar para "Descanso concluído" com `setAutoCancel(true)` e parar o serviço de vez (hoje faz `STOP_FOREGROUND_DETACH` e a notificação sobra).
   - Ao sair/cancelar o treino: parar o serviço e remover a notificação.
2. **Toque na notificação volta ao treino**: `contentIntent` abre `MainActivity` com extra `EXTRA_OPEN_WORKOUT`; `ForjaApp` navega para `WORKOUT` se houver sessão `in_progress`.
3. **Retomar treino ao reabrir o app**: `loadDashboard` busca sessão `in_progress`; se existir, restaura `ui.workout` (séries já persistidas) e abre direto a tela de treino. Timer de descanso reinicia limpo.
4. **Mídia unificada (sem imagens antigas)**:
   - Hoje `ExerciseThumb` (`Components.kt`) usa só drawables estáticos; `ExerciseMedia.imageModel` prioriza drawable antes do arquivo baixado.
   - Inverter prioridade: arquivo baixado → URL → placeholder neutro. Remover uso dos drawables antigos em Início, Treino, Biblioteca e Editor de plano.
5. **Animação ao tocar na imagem no treino**: diálogo fullscreen com vídeo em loop (Media3, mesmo player do detalhe) + instruções passo a passo; fechar/voltar retorna ao treino em andamento sem perder estado.
6. **Alongar com demonstração visual**: mapear alongamentos para mídias do catálogo Forja por similaridade de nome (`nameEn`); onde não houver correspondência, exibir instruções/dicas em destaque (mídia do Bend é criptografada, não reutilizável).
7. **Bip curto no início de cada posição** do countdown de alongamento (reusar `ToneGenerator` do `RestTimerService`).

## P4 — Funcionalidades novas

1. **6 dias/semana**: onboarding ganha opção 6; `PlanGenerator` ganha dia F (ex.: Pernas e Core, variação de C) e `coerceIn(3, 6)`; ajustar agendamento semanal.
2. **Séries extras no treino**: botão "+ Série" por exercício na `WorkoutScreen`, com tipo (normal, aquecimento, dropset, falha) reutilizando `setSetType`; insere `set_record` na hora. Editor de plano já ajusta o número fixo de séries.
3. **Registrar cardio** (modelo BeFit): tabela `cardio_sessions` (atividade, data, duração, distância, inclinação, calorias); atalho na Home e no detalhe do dia; soma no progresso (tempo ativo/semana) e entra no CSV. Migração Room v3 → v4.
4. **Lembretes de treino por dia da semana** (WorkManager/AlarmManager, horário configurável em Ajustes).

## P5 — Polimento e itens antigos

- Registrar treino manual (retroativo) e Treino Rápido avulso.
- Ofensiva diária unificada (treino + cardio + alongamento) e análises de tempo (média por treino, tempo por dia).
- UI de rotinas personalizadas de alongamento; timer de alongamento em serviço.
- Widget dinâmico com título do próximo treino.
- Mídia embarcada no APK final (Opção B).
