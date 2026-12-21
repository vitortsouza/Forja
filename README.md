# Forja

Demonstração interativa (GitHub Pages): https://vitortsouza.github.io/Forja/

Aplicativo Android offline para treino em casa com halteres, banco e cardio. Para uso pessoal, sem login, anúncios ou assinatura.

## Recursos

- Biblioteca com 295 exercícios (PT-BR), busca por nome, músculo ou equipamento, filtros por grupo e favoritos.
- Detalhe do exercício com instruções passo a passo, dicas, músculos trabalhados, exercícios similares e vídeo local.
- Plano automático de 6 semanas com divisões por objetivo (hipertrofia, força, emagrecimento e saúde), nível e 3 a 6 dias por semana.
- Onboarding com perfil: objetivo, nível, dias por semana, equipamentos, foco e lesões; o plano é gerado com base neles.
- Editor de plano: alterar séries, reps e descanso, trocar, remover ou adicionar exercícios (da biblioteca ou do detalhe).
- Evolução por exercício: melhor carga, 1RM estimado (Epley), volume total, gráfico por sessão e séries recentes.
- Registro por série: carga (kg), repetições ou tempo, tipo de série (normal, aquecimento, drop, falha), RPE e observações. O primeiro exercício do dia já vem com 1 série de aquecimento.
- Botão **+ Série** durante o treino, Treino Rápido avulso e registro manual com data retroativa.
- Pré-preenchimento de carga e repetições com base na última série do mesmo exercício.
- Timer de descanso configurável (30/60/90/120 s) com serviço em primeiro plano, notificação e alerta sonoro/vibração.
- Histórico detalhado por sessão, com séries, volume e duração.
- Progresso com total de treinos, séries, volume semanal, PRs, sequência diária unificada, tempo total, tempo semanal, média por treino e gráfico por dia.
- Cardio separado com data, duração, distância, inclinação, calorias, edição, exclusão e agregação no progresso.
- Lembretes semanais por dia e horário, com reagendamento após reinício ou mudança de horário/fuso.
- Backup e restauração em JSON (importação pede confirmação), com backup automático semanal em pasta escolhida via SAF.
- Sugestão de progressão de carga quando a última sessão bate o topo da faixa de repetições.
- Tela de recuperação em falhas de carregamento e saúde dos dados com log de diagnóstico exportável.
- Exportação do histórico em CSV (treinos por série, cardio e alongamentos).
- Alongamento: 257 exercícios e 100 rotinas reais do Bend em PT-BR, 1.239 passos com durações individuais, mídia própria, rotinas personalizadas e serviço de primeiro plano.
- Alongamento com pausa de 5 s entre posições e prévia do próximo exercício; a sessão é retomada se o Android encerrar o app.
- Treino ativo com rolagem automática para o próximo exercício, descanso apenas entre séries e encerramento automático configurável em Ajustes.
- Editor de plano com reordenação (para cima, para baixo ou posição exata) e confirmação ao remover.
- Resumo ao concluir treino ou alongamento, com duração, séries, exercícios e volume.
- Backup na nuvem versionado (8 versões por backup) com restauração de uma versão anterior.
- Widget dinâmico com o título do próximo treino e atalho para iniciá-lo.
- Reinício da semana atual e conclusão de um dia sem treinar, com avanço de semana.
- Durante treinos e alongamentos em execução, a tela permanece ligada.
- Mídia dos alongamentos embarcada no APK; download opcional da mídia da biblioteca de força para uso offline.

## Requisitos

- Android 7.0 (API 24) ou superior.
- JDK 17.
- Android SDK com `local.properties` apontando para `sdk.dir`.

## Compilar

```bash
./gradlew assembleDebug
```

APK gerado em `app/build/outputs/apk/debug/app-debug.apk`.

`./gradlew detekt testDebugUnitTest lintDebug assembleDebug` roda a análise estática e os testes usados no CI. O job de release (`assembleRelease`) usa assinatura opcional pelas variáveis `FORJA_KEYSTORE_PATH`, `FORJA_KEYSTORE_PASSWORD`, `FORJA_KEY_ALIAS` e `FORJA_KEY_PASSWORD`; sem elas, o APK é gerado não assinado.

Problemas comuns de build e recuperação estão em `docs/TROUBLESHOOTING.md`.

## Dados e mídia

O catálogo fica em `app/src/main/assets/exercises/exercises.json`. Ele reúne os 295 exercícios disponíveis. O gerador usa todo o catálogo e filtra por equipamento, nível, objetivo e dias por semana.

As imagens e vídeos da biblioteca de força são remotos. Em **Ajustes > Biblioteca offline**, o app baixa tudo uma vez para `filesDir/exercise_media`. O download usa WorkManager, exige rede e pode ser cancelado. Depois disso, a biblioteca funciona sem internet.

Os alongamentos usam `app/src/main/assets/stretches/stretches.json` (catálogo versão 2) e mídia local em `app/src/main/assets/stretches/media/`: 199 ilustrações e 197 vídeos recompressos, aproximadamente 31 MB. Alongamentos sem vídeo ou sem imagem usam a mídia disponível e, na falta das duas, o marcador visual do app. A mídia não é versionada no Git; os arquivos de origem e os scripts ficam em `tools/bend_data/`. A migração e seus critérios estão documentados em `docs/BEND_MIGRATION.md`.

Como a mídia não está no repositório, um clone limpo compila, mas não exibe as imagens/vídeos dos alongamentos. Restaure a pasta a partir do seu backup local (ou regenere com `tools/bend_extract.py`) e valide a integridade antes de gerar o APK:

```bash
python3 tools/verify_assets.py           # confere existência + checksums
python3 tools/verify_assets.py --write   # regrava o manifesto após mudanças
```

O manifesto `tools/stretch_media.sha256` é versionado e lista os 396 arquivos esperados. O script também informa arquivos extras, rotinas com IDs inválidos e mídia ausente.

Ilustrações locais: Everkinetic / Bryl Lim, CC BY-SA 4.0.

## Sincronização online

A partir da 1.11.0, **Ajustes > Sincronização** permite registrar/login em um Worker Cloudflare (D1 + R2) e sincronizar offline-first. A partir da 1.12.0 inclui backup automático semanal e detecção de conflito. Rede opcional; o app continua funcionando offline.

## Backup

**Ajustes > Backup > Exportar** grava um JSON com exercícios, plano, sessões, séries, favoritos, perfil, cardio e configurações. **Importar** substitui os dados atuais.

A partir da 1.12.0, a sincronização online (Ajustes > Sincronização) também funciona como backup automático semanal: ative "Backup automático" e "Só Wi-Fi". O envio é automático em segundo plano; a restauração é manual e cria uma cópia local de segurança. O backup na nuvem antigo (Worker `forja-backup`) foi removido em favor do sync.

## Aviso

O catálogo e a mídia derivam do aplicativo BeFit e são usados apenas para uso pessoal local. Não redistribua esses arquivos.

## Instalação/atualização

Para atualizar uma instalação existente, instale o APK atual por cima. As migrações do Room sobem de v1 até v7 e o catálogo de alongamentos é atualizado automaticamente pelo campo `version`. Esta atualização não exige limpar dados.

Se o catálogo de alongamentos aparecer vazio ou antigo, use **Ajustes > Aplicativos > Forja > Armazenamento > Limpar dados** e abra o app novamente (o catálogo v2 é recriado na primeira abertura), ou desinstale e reinstale. Antes de limpar dados, exporte um backup se quiser manter histórico e configurações.

## Correções da 1.7.1

- O plano respeita a duração média do perfil. Trinta minutos geram um treino curto; 90 minutos geram mais volume.
- A estimativa de duração por treino foi corrigida e agora inclui descanso e aquecimento.
- O editor de plano tem seletor de dias para abrir e editar qualquer treino do ciclo, com estimativa de duração.

## Correções da 1.7.0

- O gerador varia divisão, exercícios, volume, repetições e descanso por objetivo, nível e quantidade de dias.
- Todo treino começa com 1 série de aquecimento no primeiro exercício. O aquecimento não distorce volume nem recordes.
- O gerador usa os 295 exercícios do catálogo e mantém o filtro estrito de equipamentos. Sem equipamentos selecionados, o plano usa somente peso corporal.
- Vídeos dos alongamentos `Cachorro olhando para cima` e `Cachorro olhando para baixo` foram corrigidos.

## Correções da 1.6.1

- A sessão de alongamento mantém os controles fixos. Textos longos ficam resumidos, com acesso ao conteúdo completo.
- Cada passo da rotina troca o vídeo corretamente. Uma falha de mídia exibe a ilustração e não mantém o vídeo anterior.
- Salvar o perfil em Ajustes regenera o plano e atualiza a Home.
- O gerador não readmite equipamentos desmarcados. Sem equipamentos selecionados, o plano usa somente peso corporal.
- Treino Rápido e séries extras são restaurados após fechar e abrir o app.

A validação em aparelho ainda deve cobrir a rotina **Acorda**, telas pequenas e a regeneração do plano. Consulte `docs/HOTFIX_1_6_1.md`.

## Estrutura

```
app/src/main/java/com/pessoal/forja/
  MainActivity.kt          entrada, permissão de notificação e atalho do widget
  MainViewModel.kt         estado de UI, treino ativo, backup e lembretes
  UiModels.kt              modelos de estado consumidos pelas telas
  StretchSessionController.kt  timer, pausa e rascunho do alongamento
  data/                    Room, catálogos, repositório, backup, gerador de plano
  media/                   download offline e resolução de mídia
  reminder/                agendamento, worker e reagendamento de lembretes
  service/                 timer de descanso e timer de alongamento
  widget/                  widget dinâmico
  ui/                      telas Compose
docs/                      arquitetura e handoff
```

O app é PT-BR único por decisão de projeto: os textos ficam no código Kotlin, sem camada de tradução.

Consulte `docs/ARCHITECTURE.md`, `docs/TROUBLESHOOTING.md` e `docs/HANDOFF.md` para continuidade.
