# Roadmap Forja (pós 1.5.0) — concluído em 2026-12-03

> **Status:** P4, P5 e P6 implementados na versão 1.6.0. A validação final consiste em compilação, testes disponíveis e geração do APK debug; validação em aparelho permanece registrada no handoff.

Base: análise do BeFit (app.befit, v1.1.40) via adb + feedback do usuário (P3 validado: voltar ao treino OK, toque na imagem OK).

Revisão de 2026-12-03: `docs/ROADMAP_REVIEW.md` (critérios de aceite e riscos). Plano de migração dos alongamentos: `docs/BEND_MIGRATION.md`.

## Backup em nuvem — concluído

Plano em `docs/CLOUD_BACKUP.md`: Worker próprio + bucket R2 privado, envio automático semanal com hash e restauração manual confirmada. Fases manual e automática concluídas e verificadas em aparelho (Worker `forja-backup`, bucket `forja-backups`, secret `SYNC_TOKEN`). Fases futuras: histórico e criptografia no cliente.

## Hotfix 1.6.1 — concluído

A validação após instalação limpa identificou três bloqueadores, todos corrigidos:

1. Controles fixos na sessão de alongamento; textos longos usam resumo e diálogo completo.
2. `ExerciseVideoPlayer` atualiza a `PlayerView` quando a URI muda; falhas usam a ilustração.
3. Perfil editado em Ajustes regenera o plano; o gerador respeita os equipamentos selecionados.

Também foram corrigidos a restauração de Treino Rápido e a persistência de séries extras. Testes unitários do gerador, lint e build passaram. Detalhes em `docs/HOTFIX_1_6_1.md`.

## Ciclo 1.7.1 — duração e edição de dias (concluído)

1. A geração usa `durationMinutes` do perfil. Planos curtos reduzem acessórios e séries; planos longos recebem mais volume.
2. A estimativa por treino usa 40 segundos por série, descanso e aquecimento. A fórmula antiga inflava o total.
3. O editor de plano permite abrir e editar qualquer dia do ciclo, com chips A–F e estimativa de duração.
4. O fim do ciclo continua gerando um plano novo automaticamente após a semana 6. Uma confirmação e a preservação de edições manuais ficam como melhoria futura.

## Ciclo 1.7 — mídias e variabilidade de treinos (concluído)

Plano completo em `docs/PLANO_MIDIAS_E_TREINOS.md`.

Status:

1. Inventário de mídias concluído em `docs/inventario_midias.csv`, gerado por `tools/export_media_inventory.py`. O arquivo tem 552 linhas: 295 exercícios e 257 alongamentos.
2. Vídeos do par `Cachorro olhando para cima/baixo` corrigidos no código-fonte. As imagens já estavam corretas.
3. `PlanGenerator` reescrito com divisões por objetivo, nível e 3 a 6 dias. O gerador usa os 295 exercícios e mantém o filtro estrito de equipamentos.
4. Aquecimento obrigatório do primeiro exercício implementado com `warmupSets`, Room v7, numeração 1 para aquecimento e 2..(séries+1) para trabalho.
5. Aquecimento excluído de volume, recordes e 1RM, mas presente no histórico e no progresso de séries. Treino Rápido também recebe aquecimento.
6. APK 1.7.0 gerado. Testes unitários, lint e build aprovados.

O BeFit foi usado apenas como referência estrutural por extração estática. O fallback aprovado é usar referências públicas de treino, sem copiar conteúdo pago e sem acessar credenciais.

## P4 — Correções rápidas de UX (concluída)

1. **Notificação "Descanso concluído"**: hoje some em ~1,5 s. Manter visível por 30 s com auto-fechamento automático (sem toque manual em "Fechar"); substituída automaticamente ao iniciar o próximo descanso; removida ao sair/concluir o treino. Toque continua abrindo o treino.
2. **Menu inferior com 5 abas e sem quebra de linha**: mesclar Progresso + Histórico em uma única aba "Progresso" (progresso em cima, histórico rolando abaixo na mesma janela). Remove a aba "Histórico" e resolve "Progresso" quebrando linha (6 abas não cabem). `alwaysShowLabel` + texto menor como garantia.
3. **Trocar exercício ordena por grupo muscular**: no diálogo de troca do editor de plano, listar primeiro exercícios do mesmo `muscleGroup`/`bodyPart` do exercício atual; demais depois.
4. **Alongamentos — substituir heurísticas pelo catálogo real do Bend**:
   - Extração concluída: 257 textos PT-BR, 199 ilustrações, 197 vídeos e 100 rotinas reais com duração por passo.
   - Remover `StretchMedia` e o mapeamento fuzzy; usar `bendId`, `imageAsset` e `videoAsset` por alongamento.
   - Migrar Room v3 → v4, versionar o catálogo e atualizar instalações existentes.
   - Detalhes, riscos e critérios de aceite em `docs/BEND_MIGRATION.md`. Uso pessoal; não redistribuir o conteúdo do Bend.

## P5 — Funcionalidades novas (concluída)

1. **6 dias/semana**: opção 6 no onboarding; dia F no `PlanGenerator` (variação de Pernas + Core); `coerceIn(3, 6)`; agendamento semanal.
2. **Série extra no treino**: botão "+ Série" por exercício na `WorkoutScreen` com tipo (normal, aquecimento, dropset, falha); insere `set_record` na hora.
3. **Registrar cardio separado** (modelo BeFit): tabela `cardio_sessions` (atividade, data, duração, distância km, inclinação %, calorias); atalho na Home; entra no progresso e no CSV. Migração Room sequencial: v4 → v5 se P4.4 já tiver sido aplicado; caso contrário, usar a versão head vigente.
4. **Lembretes de treino por dia da semana** em Ajustes (WorkManager/AlarmManager).

## P6 — Polimento (concluída)

- Registrar treino manual (data retroativa) e Treino Rápido avulso.
- Ofensiva diária unificada (treino + cardio + alongamento) e análises de tempo (média/treino, tempo/dia).
- UI de rotinas personalizadas de alongamento; timer de alongamento em serviço de primeiro plano.
- Widget dinâmico com título do próximo treino.
- Mídia embarcada no APK final (Opção B).

## Achados do BeFit aproveitáveis

- Registrar cardio separado (atividade, duração, distância, inclinação, calorias; conta no streak diário).
- Registrar treino manual retroativo; Treino Rápido avulso; lembretes por dia da semana + "Lembrete Inteligente".
- Análises: tempo total na semana, média por treino, tempo por dia, PRs batidos; Ofensiva Diária e Sequência Semanal.
- Tags por exercício no plano: "C/ AQUECIMENTO", "DROPSET".
- Ignorados: Strava, Wear OS, moedas/check-in, anúncios (Forja é offline e pessoal).

## Sugestões futuras (não implementadas)

Estas ideias foram levantadas na auditoria de 2026-12-07 e ficam registradas
para avaliação. Nenhuma delas está no app 1.10.0.

18. **Modo guiado (um exercício por tela).** Alternativa ao scroll do treino
    ativo, com séries, timer e botão “Próximo”. Útil em telas pequenas e quando
    o celular fica no chão. Reaproveita `ActiveExercise` e `WorkoutUi`.
19. **Comparação com a sessão anterior durante o treino.** Mostrar no card
    “última: 20 kg × 10” e o delta do que está sendo digitado. Os dados já são
    consultados por `lastSetForExercise` no início da sessão.
20. **Editor de rotina de alongamento com reordenação de passos e duração por
    passo.** Hoje a rotina personalizada escolhe IDs e uma duração única; o
    `stepsJson` já suporta ordem e segundos individuais.
21. **Retenção local de backups (N exports rotativos) e restauração de um
    ponto anterior.** Complementa o versionamento na nuvem e protege contra
    sobrescrita acidental no SAF.
22. **Sugestão de deload após estagnação.** Após 3 semanas sem evolução em um
    exercício, sugerir redução de volume/carga por uma semana. Pode partir de
    `ProgressionRules` e do histórico de séries, sem nova tabela.

Ideias menores, também não implementadas: exportar/importar rotina de
alongamento em JSON; widget com a rotina de alongamento do dia; “repetir
último treino” no card de treino rápido.
