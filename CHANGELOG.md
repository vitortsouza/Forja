# Changelog

## [1.14.0] - 2026-12-21

### Adicionado

- Tela permanece ligada durante treinos e alongamentos em execução.

### Alterado

- Versão 1.14.0 (versionCode 17).

## [1.13.0] - 2026-12-19

### Adicionado

- Reinício da semana atual (marca sessões concluídas como parciais).
- Conclusão de um dia sem treinar, com avanço de semana.
- Demo interativa com tema escuro e deploy via GitHub Pages.

### Alterado

- Versão 1.13.0 (versionCode 16).

## [1.10.0] - 2026-12-07

### Adicionado

- Pausa de 5 s entre posições do alongamento, já mostrando o próximo exercício e com botão “Começar agora”.
- Retomada da sessão de alongamento após o Android encerrar o processo (rascunho em `StretchSessionStore`, válido por 12 h).
- Conclusão automática do treino ao marcar todas as séries de trabalho, com opção em Ajustes e confirmação no fim do ciclo.
- Resumo ao concluir treino ou alongamento (duração, séries, exercícios e volume), com atalho para alongar.
- Rolagem automática para o próximo exercício ao completar as séries de um exercício.
- Reordenação de exercícios no editor: para cima, para baixo ou posição exata, com reindexação transacional.
- Confirmação antes de remover exercício e indicador de salvamento no editor.
- Backup na nuvem versionado: 8 versões por backup, listagem e restauração de versão anterior no app.
- Retry com backoff (3 tentativas) para falhas de rede e 5xx no cliente da nuvem.
- detekt focado em `potential-bugs`/`coroutines`, `lintRelease` no CI, job de release com assinatura opcional e Dependabot.
- `docs/TROUBLESHOOTING.md` com recuperação de build, assinatura, backup e sessões.
- Preferência “concluir automaticamente” em `Ajustes` (`AppPreferences`, sem migração do Room).

### Corrigido

- Tela preta ao terminar a rotina de alongamento; a sessão agora volta para a lista e exibe o resumo.
- Pular alongamento não conta mais como concluído; a sessão só é `completed` ao fazer todos os passos.
- Timer do alongamento usa `SystemClock.elapsedRealtime()` e não perde segundos em segundo plano.
- Descanso não inicia mais na última série do último exercício.
- Falhas de escrita das ações da UI não derrubam mais o processo (`launchSafe` + diagnóstico).
- `android:usesCleartextTraffic="false"` e keystores/`.env` no `.gitignore`.

### Alterado

- Modelos de UI movidos para `UiModels.kt`; lógica do alongamento extraída para `StretchSessionController` (MainViewModel ~1290 linhas).
- Versão 1.10.0 (versionCode 13).

### Verificação

- `compileDebugKotlin`, `testDebugUnitTest`, `detekt`, `assembleDebug` e `assembleRelease` aprovados no WSL (JDK 17, SDK 35).
- 5 testes do Worker aprovados, incluindo versionamento e retenção.
- Release exigiu heap reduzido no WSL local (`-Xmx1536m`); o CI usa o padrão do runner.
- Sem validação em aparelho nesta rodada: fluxo de alongamento, auto-scroll, auto-conclusão e reordenação ainda precisam de teste manual.

## [1.9.0] - 2026-12-05

### Adicionado

- Backup na nuvem: envio automático semanal do mesmo JSON para um Worker próprio com R2 privado.
- Ajustes > Backup na nuvem: URL, token cifrado no Keystore, identificador, ativar/só Wi-Fi, testar, enviar e restaurar manualmente.
- Worker single-file em `cloud/src/index.js` com rotas `/v1/health`, HEAD/GET/PUT de `/v1/backups/:backupId/latest`, validação de id/JSON, limite de 30 MB e secret `SYNC_TOKEN`.
- Testes do Worker com R2 em memória (4 passando) e teste unitário das regras de configuração/conflito.
- Cópia local de segurança antes de restaurar da nuvem e aviso de conflito sem sobrescrita automática.
- Regras de backup do Android excluem token e configuração da nuvem.

### Alterado

- `BackupManager` ganhou `exportJson()` e `importJson()`, reaproveitados pelo backup local e pela nuvem.
- Versão 1.9.0 (versionCode 12).

### Verificação

- 29 testes unitários aprovados (25 anteriores + 4 regras de nuvem), 0 falhas.
- Worker: 4 testes aprovados (Deno).
- `compileDebugKotlin`, `testDebugUnitTest`, `assembleDebug` aprovados no WSL (JDK 17, SDK 35).
- Worker provisionado e testado na conta Cloudflare (`forja-backup`, bucket `forja-backups`, secret `SYNC_TOKEN`); envio e restauração verificados em aparelho.

## [1.8.0] - 2026-12-05

### Corrigido

- Inicialização com tela de erro e tentativa novamente, em vez de crash ou spinner infinito.
- Navegação restaurada após o Android encerrar o processo (detalhe, estatísticas e editor de plano).
- Backup completo com rotinas/sessões de alongamento, leitura única das séries e importação que limpa treino ativo.
- Sessões de alongamento órfãs fechadas após 24h e download de mídia cancelável.
- Fim de treino considera apenas séries de trabalho no limiar de 80%; ciclo pede confirmação e preserva ajustes manuais.
- Streak e início de semana usam calendário local, sem erro nas trocas de horário de verão.
- Editor de plano salva com debounce; alvos de toque de 48dp; exclusões pedem confirmação.
- Equipamentos restantes do catálogo mapeados; lesões e foco do perfil passam a influenciar o plano.
- Desmarcar série não apaga mais carga/reps; série sem repetições não é concluída; volume ignora aquecimento.
- Versão real em Ajustes, setup da Home vindo do perfil e permissão de notificação pedida no contexto.

### Adicionado

- Sugestão de progressão de +2,5 kg quando a última sessão bate o topo da faixa.
- Backup automático semanal em pasta escolhida via SAF.
- Log local de diagnóstico e tela de saúde dos dados, com exportação.
- Testes de calendário/DST, regras de treino, progressão, lesões e migração Room.

### Alterado

- Gradle 8.9, AGP 8.7.3, Kotlin 2.0.21, Compose BOM 2024.10.01, targetSdk 35 e CI no GitHub Actions.
- Catálogo de força com gating por versão; worker de lembrete faz consulta leve.
- Código morto removido e decisão de interface somente PT-BR documentada.

### Verificação

- 24 testes unitários aprovados, 0 falhas (inclui DST, regras de treino, progressão, lesões e gerador).
- `assembleDebugAndroidTest` compilou o teste de migração 6→7; não foi executado por falta de emulador/aparelho.
- `lintDebug` e `assembleDebug` aprovados no WSL (JDK 17, SDK 35).
- APK debug 1.8.0: 53.174.794 bytes.
- SHA-256: `4f9f8fc7247938fe22db3956ed6f7caed52bea3766f21f52825baf01233d3267`.

## [1.7.1] - 2026-12-04

### Corrigido

- A geração do plano agora respeita a duração média escolhida no perfil. Planos de 30 minutos recebem menos exercícios e séries; planos longos recebem mais volume.
- A estimativa de duração por treino usa 40 segundos por série mais o descanso configurado, incluindo o aquecimento. A estimativa inflada de ~114 minutos foi corrigida.
- O editor de plano mostra um seletor com todos os dias do ciclo. É possível abrir e editar qualquer dia, não apenas o próximo treino.
- O editor exibe a estimativa de duração do dia selecionado.

### Verificação

- 9 testes unitários aprovados, incluindo duração curta versus longa.
- Lint sem erros bloqueantes.
- APK debug 1.7.1: 52.190.708 bytes.
- SHA-256: `d9d84a942ae7daf1a007a9c16f2908341616481480b083114d8df2ec1cc95274`.

## [1.7.0] - 2026-12-04

### Adicionado

- Gerador de planos reescrito com divisões por objetivo (hipertrofia, força, emagrecimento e saúde), nível e 3 a 6 dias por semana.
- Seleção por padrões de movimento (agachamento, dobradiça, empurrar, puxar, core e cardio), com rotação por ciclo para variar os exercícios.
- Série de aquecimento automática no primeiro exercício de cada dia do plano e do Treino Rápido, com carga em torno de 40% e 12 repetições.
- Campo `warmupSets` em `plan_exercises` e migração do Room v6 para v7.
- Selo de aquecimento no editor de plano e suporte ao campo no backup JSON.
- Inventário de mídias em `docs/inventario_midias.csv`, com 295 exercícios e 257 alongamentos, gerado por `tools/export_media_inventory.py`.
- Template de correções de mídia em `docs/correcoes_midias.csv`.
- Plano do ciclo 1.7 em `docs/PLANO_MIDIAS_E_TREINOS.md`.

### Alterado

- O gerador usa os 295 exercícios do catálogo e mantém o filtro estrito de equipamentos. Equipamentos não marcados continuam excluídos.
- Volume, repetições e descanso variam por objetivo. Força usa 4 a 6 repetições em compostos com 5 séries; emagrecimento usa 12 a 15 repetições e descanso curto.
- O aquecimento não conta em volume, recordes ou 1RM, mas aparece no histórico e no progresso de séries.

### Corrigido

- Vídeos dos alongamentos `Cachorro olhando para cima` e `Cachorro olhando para baixo` foram trocados. As imagens já estavam corretas.

### Verificação

- 8 testes unitários do gerador de plano aprovados.
- Lint sem erros bloqueantes.
- APK debug 1.7.0 gerado, com Room v7 e catálogo de alongamentos v2.
- Tamanho do APK: 52.186.460 bytes.
- SHA-256: `51a49619efd98daea8c38d74f40327e60f52910b892449755f707aa700c2118f`.

## [1.6.1] - 2026-12-04

### Corrigido

- Controles da sessão de alongamento permanecem visíveis com textos longos.
- Textos de adaptações e dicas usam resumo com acesso ao conteúdo completo.
- Vídeo de alongamento troca corretamente entre os passos da rotina.
- Falha de vídeo usa a ilustração sem manter o quadro anterior.
- Salvar o perfil em Ajustes regenera o plano após confirmação.
- O gerador respeita os equipamentos marcados e não readmite itens removidos.
- Seleção vazia de equipamentos usa somente peso corporal.
- Treino Rápido é restaurado após fechar e abrir o app.
- Séries extras são persistidas e restauradas.

### Verificação

- 5 testes unitários do gerador de plano aprovados.
- Lint sem erros bloqueantes.
- APK debug gerado; banco Room permanece na versão 6 e o catálogo de alongamentos na versão 2.

## [1.6.0] - 2026-12-03

### Adicionado

- Fases P4.1 a P6 do roadmap concluídas.
- Cardio separado, lembretes semanais, seis dias por semana e série extra.
- Treino Rápido, treino manual retroativo, widget dinâmico e rotinas personalizadas.
- Catálogo real do Bend com mídia embarcada.

## [1.5.0] - 2026-12-02

### Adicionado

- Retomada de treino: sessão `in_progress` é restaurada ao reabrir o app (fecha automaticamente só após 24 h). Reabrir com treino ativo abre direto a tela de treino.
- Toque na notificação de descanso volta ao treino em andamento.
- Demonstração em vídeo/imagem ao tocar na miniatura do exercício em qualquer tela (Início, Treino, Biblioteca, Editor de plano), com instruções e dicas; fechar retorna à tela anterior sem perder o treino.
- Alongamento: bip curto no início de cada posição; demonstração visual quando há exercício equivalente no catálogo (`StretchMedia`), na biblioteca e durante a sessão.

### Alterado

- Notificação de descanso usa cronômetro do sistema (`setUsesChronometer` + `setChronometerCountDown`), sem atualizações por segundo (menos bateria) e sem barra de progresso travada. Ao concluir, vira "Descanso concluído" com auto-cancel e o serviço remove a notificação.
- Mídia unificada: arquivo baixado → URL; ilustrações estáticas antigas removidas do projeto e de todas as telas.
- 39 exercícios locais sem mídia ganharam URLs de exercícios equivalentes do catálogo BeFit (mapeamento curado em `exercises.json`, campo `mediaAliasOf`). `ExerciseCatalog.ensureLoaded` agora reconcilia sempre e preenche campos de mídia ausentes no banco.
- Catálogo: cardio local (esteira/bicicleta/spinning/corda, 8 itens) ficou sem imagem por não haver equivalente com mídia.

## [1.4.0] - 2026-12-02

### Adicionado

- Módulo **Alongamento** (inspirado no Bend): 257 alongamentos e 100 rotinas em PT-BR em `assets/stretches/stretches.json`, gerados por `tools/generate_stretches.py` a partir das strings do APK do Bend (uso pessoal, sem redistribuição).
- Aba "Alongar" na navegação: rotinas por área, biblioteca com busca, dicas/modificações por exercício, sessões recentes e sequência (streak) de dias.
- Player de rotina de alongamento: contagem regressiva por posição (30s/60s), pausa, anterior, pular, progresso e conclusão parcial.
- Rotinas personalizadas de alongamento no repositório (`saveCustomRoutine`).
- Exportação do histórico em **CSV** (treinos com séries + sessões de alongamento) em Ajustes.
- **Widget** de tela inicial "Forja: próximo treino" que abre o app e inicia o próximo treino automaticamente.
- Room schema **v3** com migração 2 → 3 (`stretches`, `stretch_routines`, `stretch_sessions`).

### Corrigido

- Onboarding: linha de objetivos agora rola horizontalmente; "Saúde" não quebra mais na vertical.

## [1.3.0] - 2026-12-01

### Adicionado

- Onboarding com perfil do usuário: objetivo, nível, dias por semana, duração, equipamentos, foco, lesões, altura e peso. Salvar regenera o plano do ciclo atual.
- Geração de plano por equipamento e nível (3/4/5 dias), com séries/reps ajustadas ao objetivo.
- Editor de plano: alterar séries, reps e descanso por exercício; trocar ou remover exercícios; adicionar exercício a um treino a partir da biblioteca ou da tela de detalhe.
- Filtro "Favoritos" na biblioteca.
- Tela de evolução por exercício: melhor carga, 1RM estimado (Epley), volume total, gráfico de 1RM por sessão e séries recentes.
- Confirmação antes de importar backup (avisa que substitui todos os dados).

## [1.2.0] - 2026-12-01

### Alterado

- App renomeado para **Forja**; `applicationId` agora é `com.pessoal.forja` (requer reinstalar).
- Banco local renomeado para `forja.db`; arquivo de backup padrão `forja-backup.json`.

## [1.1.0] - 2026-12-01

### Adicionado

- Biblioteca offline com 295 exercícios em PT-BR (`assets/exercises/exercises.json`).
- Busca por nome, músculo e equipamento; filtros por grupo; favoritos.
- Tela de detalhe com instruções, dicas, músculos, similares e player de vídeo local (Media3).
- Registro por série: carga, repetições/tempo, tipo de série, RPE e observações.
- Pré-preenchimento com a última série registrada do exercício.
- Timer de descanso configurável com serviço em primeiro plano, notificação, som e vibração.
- Histórico detalhado por sessão (séries agrupadas, volume e duração).
- Tela de progresso com volume semanal e recordes pessoais.
- Exportação e importação de backup em JSON.
- Download único de imagens e vídeos para uso offline (WorkManager).

### Alterado

- Banco Room migrado para schema v2 com migração 1 → 2.
- `finishSession` agora classifica sessões como `completed` ou `partial`; treinos sem séries não contam na semana.
- Plano gerado usa o descanso padrão configurado quando o exercício não define um valor próprio.
- Manifest inclui permissões de internet, notificação e serviço em primeiro plano.

### Corrigido

- Treino sem nenhuma série não marca mais o dia como concluído.
- Cargas e repetições passam a ser registradas por série, não apenas por exercício.
- Timer não depende mais do ciclo de vida da tela.

### Conhecido

- A mídia do BeFit é baixada do servidor original; o app é utilizável sem ela, mas sem vídeos.
- Sessões parciais ficam no histórico e não contam para a semana.
- O catálogo completo é somente leitura; não há criação de exercícios personalizados.
