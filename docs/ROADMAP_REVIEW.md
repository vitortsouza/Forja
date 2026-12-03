# Revisão do roadmap Forja — 2026-12-03

Revisão dos planos pendentes em `docs/ROADMAP.md`. O foco é reduzir risco de implementação, definir critérios de aceite e ordenar o trabalho por impacto.

## Resumo executivo

1. O item P4.4 (alongamentos) deixou de ser uma correção de heurísticas. A extração do Bend permite substituir o catálogo inteiro por dados reais e mídia explícita. O plano está em `docs/BEND_MIGRATION.md`.
2. P4.1, P4.2 e P4.3 continuam sendo ganhos rápidos e independentes. Recomendo entregá-los antes da migração de alongamentos.
3. P5.3 (cardio) tem o maior valor funcional entre os itens novos, mas exige migração de banco e agregações. P5.2 (série extra) tem valor alto e risco médio. P5.4 (lembretes) tem risco alto de comportamento em background. P5.1 (6 dias) deve vir depois de validar recuperação e volume.
4. Antes de qualquer item que altere o banco, criar uma versão de catálogo e um caminho de atualização para instalações existentes. Hoje `StretchCatalog.ensureLoaded` só popula quando a tabela está vazia.

## P4 — Correções rápidas de UX

### P4.1 Notificação de descanso

Situação atual: a notificação some em cerca de 1,5 s.

Sugestões:

- Usar um único ID de notificação por sessão e `setTimeoutAfter(30_000)` para o fechamento automático.
- Cancelar e recriar a notificação quando o descanso começar, terminar, for cancelado ou o treino for concluído. Evitar empilhar notificações.
- Não usar `setOngoing(true)` se o usuário também precisa poder dispensar. Se usar, remover o flag ao concluir.
- Toque deve abrir o treino ativo. Reutilizar o deep link já existente do `PendingIntent`.
- Android 13+: verificar `POST_NOTIFICATIONS` antes de publicar. Se negado, manter o timer e o som, mas não falhar.
- Testar: tela bloqueada, app em segundo plano, processo morto, próximo descanso iniciado antes dos 30 s, descanso cancelado e treino finalizado.
- Critério de aceite: a notificação fica visível por 30 s, é substituída pelo próximo descanso e desaparece ao final sem ação manual.

### P4.2 Cinco abas no menu inferior

Sugestões:

- Mesclar Progresso e Histórico em uma tela com o resumo no topo e a lista rolável abaixo. Manter uma única rota de navegação para evitar dois botões “voltar”.
- Preservar deep links e o estado da aba ao girar a tela ou trocar de processo. Testar recomposição.
- Usar `NavigationBarItem` com `alwaysShowLabel = true` e tipografia menor. Validar em 360 dp de largura e com fonte do sistema em 1,3x.
- Se o menu crescer novamente, preferir um item “Mais” em vez de espremer seis abas.
- Critério de aceite: cinco abas visíveis sem quebra de linha, sem corte de rótulo e com navegação de volta previsível.

### P4.3 Ordenação no diálogo de troca

Sugestões:

- Ordenação estável: primeiro mesmo `muscleGroup`, depois mesmo `bodyPart`, depois nome.
- Não reordenar após cada seleção; manter o item escolhido visível.
- Exibir um separador ou selo “Mesmo grupo” para explicar a ordem.
- Testar exercícios sem grupo, grupos vazios e biblioteca filtrada.
- Critério de aceite: o primeiro bloco contém apenas exercícios do mesmo grupo, sem duplicatas e sem saltos ao selecionar.

### P4.4 Alongamentos e mídia

Este item foi substituído pela extração do Bend. O catálogo novo tem 257 textos, 199 exercícios com ilustração, 197 com vídeo e 100 rotinas reais. Não usar mais regras fuzzy do `StretchMedia`.

O plano completo, incluindo migração Room, versionamento de catálogo, remoção das regras antigas e critérios de aceite, está em `docs/BEND_MIGRATION.md`.

## P5 — Funcionalidades novas

### P5.1 Seis dias por semana

Sugestões:

- Não gerar seis dias consecutivos de carga. Usar rotação com pelo menos um dia leve ou de recuperação ativa.
- Definir a divisão antes de alterar o gerador: por exemplo, Push/Pull/Legs duas vezes, com variação de volume no segundo bloco.
- Adicionar validação de volume semanal e de grupos musculares para evitar sequências como pernas em dias seguidos.
- Atualizar onboarding, `PlanGenerator`, `coerceIn(3, 6)`, textos e o editor de plano.
- Testes: 3, 4, 5 e 6 dias; todos os equipamentos; todos os níveis; lesões que restringem grupos.
- Critério de aceite: seis dias são gerados sem dias de descanso ausentes, sem grupo repetido em excesso e com o dia F preenchido.

### P5.2 Série extra no treino

Sugestões:

- Definir os tipos antes da UI: normal, aquecimento, dropset e falha. Cada tipo precisa de regra de volume e de exibição.
- Inserir a série logo após a série atual e persistir imediatamente, para sobreviver a morte do processo.
- Integrar com o timer de descanso e com o cálculo de PR/volume. Aquecimento não deve contar como PR.
- Permitir desfazer a última série extra e editar/remover uma série existente.
- Cuidado com o índice `setNumber`: recalcular após inserção ou usar posição separada.
- Testes: inserir no meio, inserir na última série, sair e voltar ao treino, concluir treino, exportar CSV.
- Critério de aceite: a série aparece na ordem correta, persiste, entra no volume e pode ser desfeita.

### P5.3 Cardio separado

Sugestões:

- Modelar `cardio_sessions` com: `id`, `activity` (enum/texto), `startedAt`, `durationSeconds`, `distanceMeters`, `inclinePercent`, `calories`, `notes`, `createdAt`.
- Guardar duração em segundos e distância em metros para evitar arredondamento. Converter para km apenas na UI/CSV.
- Definir fuso horário e regra de data: usar o instante local no momento do registro e a mesma função de `dayKey` dos treinos.
- Incluir editar e excluir; sem isso, um erro de digitação contamina progresso e streak.
- Migração Room v3 → v4 com teste de banco real. Fazer backup antes de migrar.
- Atualizar progresso, CSV, sequência diária e eventual widget.
- Critério de aceite: registrar, editar, excluir, listar, exportar e agregar cardio sem afetar treinos de força.

### P5.4 Lembretes por dia da semana

Sugestões:

- Android 12+ exige permissão para alarmes exatos. Preferir `AlarmManager` exato com fallback para WorkManager inexato quando a permissão for negada.
- Pedir `POST_NOTIFICATIONS` no momento certo e explicar o benefício.
- Reagendar após `BOOT_COMPLETED`, atualização do app, mudança de fuso e mudança de horário do sistema.
- Um lembrete por dia da semana, com deep link para o treino do dia. Evitar notificação se o treino já foi concluído.
- Testar reinício do aparelho, modo economia de bateria, permissão negada e horário no passado.
- Critério de aceite: o lembrete dispara no dia/hora configurados, abre o treino correto e não duplica após reinício.

## P6 — Polimento

- **Mídia embarcada (Opção B):** decidir entre embutir ~95 MB ou comprimir os vídeos. Ver `docs/BEND_MIGRATION.md`. Medir APK, tempo de instalação e espaço ocupado.
- **Timer de alongamento em primeiro plano:** declarar tipo de serviço e permissão corretos para Android 14+. O timer atual roda no ViewModel e para se o processo morrer.
- **Widget dinâmico:** atualizar via WorkManager e após concluir treino; evitar atualização a cada segundo.
- **Streak unificado:** depende do schema de cardio e de alongamento. Implementar depois de P5.3 e da migração de alongamentos.
- **Rotinas personalizadas:** reutilizar o modelo de passos com duração por exercício, não apenas `holdSeconds` global.

## Melhorias transversais

1. **Versionamento de catálogo:** incluir `version` no JSON e regra de atualização. Não usar apenas `count() == 0`.
2. **Migrações testadas:** criar teste instrumentado ou roteiro manual para cada versão de Room. Guardar um banco v3 de amostra. As versões são sequenciais: P4.4 e P5.3 não podem ambas declarar v3 → v4; a segunda migração parte da versão head real (por exemplo, v4 → v5).
3. **Critérios de aceite por item:** os itens atuais descrevem intenção, mas não como validar. Adicionar critérios evita retrabalho.
4. **Licenciamento:** manter aviso de uso pessoal e não redistribuir mídia do Bend. Não commitar os arquivos de mídia no Git; manter script reproduzível.
5. **Tamanho e desempenho:** medir APK, instalação e abertura após embutir mídia. Assets grandes não são carregados em memória, mas aumentam o download/instalação.
6. **Ordem sugerida:** P4.1, P4.2, P4.3, P4.4 (migração de alongamentos), P5.3, P5.2, P5.1, P5.4, P6. A ordem pode mudar se cardio for prioridade de produto.
