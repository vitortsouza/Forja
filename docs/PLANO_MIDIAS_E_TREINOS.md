# Inventário de mídias e variabilidade de treinos

## Estado em 2026-12-04

Fases 1 a 5 concluídas. Os APKs 1.7.0 e 1.7.1 foram gerados com o gerador reescrito, o aquecimento automático e a geração sensível à duração.

- O inventário de mídias está em `docs/inventario_midias.csv`.
- Os vídeos do par cachorro foram corrigidos no código-fonte e entram nos APKs 1.7.0 e 1.7.1.
- O gerador usa os 295 exercícios e varia divisão, exercícios, volume, repetições e descanso por objetivo, nível, dias e duração escolhida.
- Todo treino inicia com 1 série de aquecimento no primeiro exercício. O aquecimento não conta em volume, PRs ou 1RM.
- O editor de plano permite alternar entre todos os dias do ciclo e mostra a estimativa de duração.
- Testes unitários, lint e build passaram.
- Correções de mídia ainda podem ser registradas em `docs/correcoes_midias.csv` para uma próxima etapa.

## Fase 1 — Inventário de mídias

Arquivo gerado: `docs/inventario_midias.csv`.

Script reproduzível: `tools/export_media_inventory.py`.

O CSV usa separador `;` e UTF-8 com BOM para abrir corretamente no Excel em português. A ordenação é por tipo, grupo e nome.

Conteúdo:

- 552 linhas de dados: 295 exercícios e 257 alongamentos.
- Exercícios: 287 com nome de arquivo de vídeo e 287 com nome de arquivo de imagem; 8 sem vídeo e 8 sem imagem.
- Alongamentos: 197 com vídeo local, 60 sem vídeo, 199 com imagem local e 58 sem imagem.
- Dos 60 alongamentos sem vídeo, 58 também não têm imagem e 2 usam somente a ilustração.
- A mídia dos exercícios é remota. O caminho esperado no aparelho é `files/exercise_media/<arquivo>`, e a URL original também aparece no CSV.
- A mídia dos alongamentos está no APK, em `app/src/main/assets/stretches/media/videos` e `app/src/main/assets/stretches/media/images`.
- O CSV verifica a existência e o tamanho dos arquivos locais dos alongamentos. Também registra a duração dos vídeos quando o `ffprobe` está disponível.

Colunas:

```text
tipo;id;slug;bend_id;nome;nome_en;grupo;nivel;equipamento;
animacao_pasta;animacao_arquivo;animacao_caminho;animacao_existe;
animacao_bytes;animacao_duracao_s;
imagem_pasta;imagem_arquivo;imagem_caminho;imagem_existe;
origem;url_animacao;observacao
```

Correções do usuário devem ser registradas em `docs/correcoes_midias.csv`, com as colunas:

```text
id;tipo;nome;campo;valor_atual;valor_correto;observacao
```

O CSV de inventário não deve ser editado à mão. Correções entram no arquivo de correções e depois são aplicadas ao catálogo ou aos arquivos de mídia.

Observação de versionamento: `app/src/main/assets/stretches/media/` está no `.gitignore`. Os arquivos de vídeo e imagem não entram no commit normal do Git. A correção dos vídeos do cachorro existe no diretório local e no backup `.tar.gz`, mas não aparece em `git status`. O APK 1.7.1 inclui os arquivos locais corrigidos.

## Fase 2 — Vídeos do cachorro

O par estava invertido apenas no conteúdo dos vídeos. As imagens já estavam corretas.

Antes da troca:

- `video_00003.mp4`: `edcd184857ffed5b9d4f9df1687c37299fef68e364b565989205d4ae241aeef2`.
- `video_00004.mp4`: `b5f93828ad7791f3e6aff02f2099f433ea050fa3b475ca564efcf933eb70cc8f`.

Depois da troca:

- `video_00003.mp4` recebeu o conteúdo de cachorro olhando para cima.
- `video_00004.mp4` recebeu o conteúdo de cachorro olhando para baixo.
- Os nomes dos arquivos e as referências do JSON foram preservados.
- A mesma troca foi aplicada em `tools/bend_data/media/videos`, para que uma futura regeneração do catálogo não reintroduza o erro.
- Quadros extraídos em 7 s e 8 s confirmaram as posições corretas.

## Fase 3 — BeFit e referências

A extração estática do APK do BeFit foi concluída.

- Pacote: `app.befit`, versão 1.1.40, `versionCode 145`.
- O APK não é depurável. A extração usou apenas o APK base.
- `custom-workout-plans.json` contém 4 grupos e 24 modelos.
- Os modelos trazem nível, frequência semanal, gênero, objetivos, séries, repetições, descanso e músculos exigidos por frequência de 1x, 2x e 3x.
- Objetivos disponíveis: hipertrofia, força, definição e condicionamento geral.
- Os modelos não contêm plano pessoal final nem IDs de exercícios.
- `exercises_pt.json` também está no APK.

Uso permitido: apenas como referência estrutural, para uso pessoal. Não redistribuir conteúdo pago do BeFit.

Se for necessária a extração de um plano pessoal exato, a alternativa é automação de tela por ADB, com o app aberto e o perfil já configurado. Essa opção não acessa tokens, `.env` ou credenciais. O fallback aprovado é usar referências públicas de treino por nível e objetivo, sem copiar conteúdo pago.

## Fase 4 — Gerador de planos

### Diagnóstico

- `PlanGenerator` monta seis dias fixos A–F.
- `daysPerWeek` apenas faz `take(count)`. Mudar de 3 para 6 dias não altera a divisão nem os exercícios dos dias existentes.
- `matchesLevel` trata iniciante como até intermediário. Avançado também aceita tudo.
- Apenas 57 exercícios têm `isPlanEligible = true`: 53 iniciantes, 3 intermediários e 1 avançado. Isso impede variação real por nível.
- O objetivo altera somente séries e repetições. Não altera seleção, ordem, descanso ou divisão semanal.
- Não existe aquecimento na geração.
- `GymRepository` entrega ao gerador apenas os exercícios marcados como elegíveis.

### Correções planejadas

1. Auditar os 238 exercícios excluídos por `isPlanEligible` e separar exclusão legítima de exclusão excessiva.
2. Usar todos os exercícios compatíveis com equipamento e nível, não apenas os 57 atuais.
3. Corrigir a semântica de nível:
   - iniciante usa somente exercícios iniciantes;
   - intermediário usa iniciantes e intermediários, priorizando intermediários;
   - avançado usa intermediários e avançados, priorizando avançados;
   - exercícios iniciantes só entram como último recurso quando faltar um padrão de movimento.
4. Normalizar grupos `Braços` e `Corpo inteiro`.
5. Montar divisões diferentes conforme os dias:
   - 3 dias: corpo inteiro A/B/C;
   - 4 dias: superior/inferior/superior/inferior;
   - 5 dias: push/pull/legs/superior/inferior;
   - 6 dias: push/pull/legs duas vezes.
6. Selecionar por padrão de movimento: agachamento, dobradiça de quadril, empurrar e puxar horizontal, empurrar e puxar vertical, avanço, core, braços e cardio.
7. Evitar repetição do mesmo exercício no dia e repetição excessiva na semana.
8. Usar rotação determinística por ciclo e perfil. O plano não pode mudar ao reabrir o app.
9. Preservar os filtros de equipamento em todos os fallbacks. Equipamento removido nunca pode voltar.
10. Aplicar volume e descanso por objetivo:
    - hipertrofia: 3–4 séries, 8–12 repetições, 60–90 s;
    - força: 4–5 séries, 3–6 repetições, 120–180 s, compostos primeiro;
    - emagrecimento: 2–3 séries, 12–15 repetições, 30–45 s, circuito ou supersérie com finalizador de cardio;
    - saúde: 2–3 séries, 10–15 repetições, 45–60 s, menor impacto e mais mobilidade.
11. Aplicar volume por nível:
    - iniciante: menos exercícios e séries, variações simples, sem falha;
    - intermediário: volume médio, mais variações, RIR 1–2;
    - avançado: mais séries, prioridade para exercícios avançados, técnicas de intensidade opcionais.

### Critérios de variação

- Mesmo perfil e mesmo ciclo: plano estável.
- Perfil diferente: plano diferente.
- Ciclo seguinte: parte dos exercícios muda.
- Dias diferentes: divisão e exercícios diferentes.
- Nenhum dia vazio.
- Nenhum equipamento não marcado.
- Nenhum exercício inadequado ao nível entra como primeira opção.

## Fase 5 — Aquecimento

Recomendação: campo explícito no plano, sem inferência frágil.

- Adicionar `warmupSets` em `plan_exercises`.
- Subir o Room para a versão 7, com migração e backup.
- `sets` continua sendo o número de séries de trabalho.
- `warmupSets = 1` somente no primeiro exercício de cada dia.
- O total planejado do dia soma séries de trabalho e aquecimento.
- A primeira série aparece com o selo **Aquecimento**.
- A carga do aquecimento fica em cerca de 50% da carga de trabalho.
- Em peso corporal, o aquecimento usa mobilidade ou variação mais simples.
- Repetições do aquecimento: 10–15.
- Descanso depois do aquecimento: 45–60 s.
- O aquecimento conta no progresso da sessão, mas não entra em recorde pessoal nem no volume de trabalho.
- Persistência usa `setType = "aquecimento"`.
- A restauração preserva tipo e numeração.
- Treino Rápido também recebe aquecimento no primeiro exercício.
- Cardio como primeiro exercício usa 3–5 minutos em intensidade baixa.

Alternativa sem migração: inferir que a primeira série do primeiro exercício é aquecimento. É menos confiável e não recomendada.

## Sugestões adicionais

- Botão **Trocar exercício** no treino e no editor, respeitando equipamento e nível.
- Usar os campos `injuriesCsv` e `focusCsv` para excluir ou priorizar exercícios.
- Semana de deload a cada 4–6 ciclos.
- Progressão baseada no histórico: sugerir carga e repetições da última sessão.
- Aviso quando poucos exercícios compatíveis impedirem variedade.
- Teste de integridade do CSV: toda linha tem caminho ou URL; toda mídia local existe.
- Folha de contato com miniaturas por grupo para acelerar a validação manual.
- Testes de regressão para planos de 3–6 dias, 4 objetivos e 3 níveis.

## Critérios de aceite

- CSV com 552 linhas abre no Excel e mostra pasta, arquivo e caminho.
- CSV lista os 8 exercícios sem arquivo local com URL e observação.
- Vídeos do cachorro corrigidos e validados.
- Dias 3, 4, 5 e 6 geram divisões diferentes.
- Iniciante, intermediário e avançado geram seleções diferentes.
- Hipertrofia, força, emagrecimento e saúde geram volumes e descansos diferentes.
- Nenhum equipamento removido aparece no plano.
- Todo treino começa com exatamente uma série de aquecimento no primeiro exercício.
- Aquecimento sobrevive a fechar e reabrir o app.
- Testes unitários, lint e build passam.
- Documentação atualizada: README, CHANGELOG, ARCHITECTURE, HANDOFF e ROADMAP.

## Ordem de execução

1. Gerar CSV. Concluído.
2. Corrigir vídeos do cachorro. Concluído.
3. Usuário valida CSV e envia correções. Aguardando.
4. Aplicar correções de mídia.
5. Refatorar `PlanGenerator`.
6. Implementar aquecimento com migração.
7. Gerar APK, executar testes, atualizar documentação e criar backup.
