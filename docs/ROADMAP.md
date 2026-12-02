# Roadmap Forja (pós 1.5.0)

Base: análise do BeFit (app.befit, v1.1.40) via adb em 2026-12-02 + feedback do usuário.

**P3 concluído em 1.5.0** (ver CHANGELOG): notificação de descanso, retomada de treino, mídia unificada, demo ao tocar, alongamento com demo/bip. Restou do escopo original: 8 exercícios de cardio sem mídia (sem equivalente no catálogo; exibem placeholder neutro + instruções).

## Achados do BeFit aproveitáveis

- **Registrar cardio separado do treino**: atividade (Caminhada na Esteira, Corrida na Esteira, Bicicleta, Outros), data, duração, distância (km), inclinação (%), calorias. Conta na ofensiva diária. Botão "REGISTRAR CARDIO" também no detalhe do dia do plano.
- **Registrar treino manual** (data retroativa) e **Criar Treino Rápido** (sessão avulsa fora do plano).
- **Lembretes de treino** por dia da semana com horário + "Lembrete Inteligente".
- **Análises**: tempo total na semana, média por treino, tempo por dia, treinos/semana, PRs batidos.
- **Ofensiva Diária** (streak) e Sequência Semanal.
- Tags por exercício no plano: "C/ AQUECIMENTO", "DROPSET".
- Ignorados: Strava, Wear OS, moedas/check-in, anúncios (Forja é offline e pessoal).

## P4 — Funcionalidades novas (próximo)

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
