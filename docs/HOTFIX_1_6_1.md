# Plano de correção 1.6.1

## Contexto para continuidade

Este documento registra os defeitos confirmados após a instalação limpa da versão 1.6.0 e o plano aprovado para investigação e correção. Nenhuma correção de código deste plano foi iniciada. A versão atual continua sendo `versionCode = 7` e `versionName = "1.6.0"`, com Room v6.

As fases originais P4, P5 e P6 estão implementadas. O APK 1.6.0 foi compilado, passou no lint e está documentado em `docs/HANDOFF.md`. O usuário limpou os dados, desinstalou e reinstalou o aplicativo; os três defeitos abaixo continuaram presentes. Portanto, uma nova limpeza de dados não é a solução.

O trabalho deve começar por `git status`, seguido do backup obrigatório definido no `AGENTS.md`. Não alterar o catálogo Bend nem gerar outra versão de catálogo para corrigir estes defeitos. O problema está na apresentação, no ciclo de vida do player e na geração do plano.

## Prioridade 1 — Controles e textos da sessão de alongamento

### Sintoma

Em exercícios com muito texto, o botão **Pular exercício** e os demais controles ficam fora da área visível. A tela principal não permite alcançá-los por rolagem.

### Causa confirmada

Em `app/src/main/java/com/pessoal/forja/ui/StretchSessionScreen.kt`:

- Os campos `modifications` e `tips` são renderizados integralmente.
- Os textos do catálogo possuem vários blocos separados por linhas vazias.
- Há espaçadores com peso antes e depois do conteúdo.
- O timer circular ocupa 200 dp.
- Não existe rolagem na estrutura principal da sessão.

O botão existe no código, mas o layout o empurra para fora da tela.

### Correção planejada

1. Manter uma coluna externa com altura da tela.
2. Colocar somente o conteúdo central em uma área com `weight(1f)` e `verticalScroll`.
3. Manter os controles inferiores fora da área rolável e sempre visíveis.
4. Remover os espaçadores elásticos que empurram os controles.
5. Reduzir mídia e timer em telas de pouca altura, sem remover as informações essenciais.
6. Separar os blocos de `tips` e `modifications` em tópicos na apresentação.
7. Remover linhas vazias duplicadas somente na UI; não modificar os textos-fonte do catálogo.
8. Mostrar um resumo curto durante a sessão e disponibilizar o texto integral por **Ver detalhes**.
9. Preservar instruções e alertas de segurança no detalhe acessível.

### Critérios de aceite

- **Pular exercício**, pausa e navegação permanecem visíveis sem depender do comprimento do texto.
- O conteúdo longo pode ser lido por rolagem ou pelo diálogo de detalhes.
- A tela funciona em aparelho pequeno e em orientação horizontal.
- Avançar e voltar não perde o estado da sessão.
- Não há alteração no JSON, nas durações ou nas regras da rotina.

## Prioridade 2 — Vídeo preso no primeiro exercício

### Sintoma

Na rotina **Acorda**, o vídeo continua mostrando o primeiro exercício quando a sessão avança para os demais passos.

### Causa confirmada

Em `app/src/main/java/com/pessoal/forja/ui/Components.kt`, `ExerciseVideoPlayer` cria um novo `ExoPlayer` por meio de `remember(uri)`, mas o `AndroidView` só possui `factory`. A `PlayerView` existente não recebe o novo player quando a URI muda.

A troca de URI, portanto, cria outro player sem atualizar a view que continua exibindo o player anterior.

O catálogo não é a causa:

- A rotina Acorda usa os bendIds `00000`, `00001`, `00002`, `00003`, `00014`, `00004`, `00026` e repete `00000` no último passo.
- Cada passo distinto possui seu próprio vídeo.
- Existem 197 valores de `videoAsset`, todos únicos.
- Nenhum arquivo referenciado está ausente dos assets.
- Os alongamentos `00126` e `00127` não possuem vídeo e devem usar a ilustração.

### Correção planejada

1. Adicionar o callback `update` do `AndroidView` e atribuir o player atual à `PlayerView`.
2. Garantir que a mudança de URI reinicie a mídia no início e respeite o estado de reprodução esperado.
3. Manter a liberação do player anterior no `DisposableEffect`, sem reutilizar instâncias liberadas.
4. Associar o conteúdo ao identificador do alongamento atual quando necessário para impedir estado visual residual.
5. Exibir carregamento enquanto o vídeo não estiver pronto.
6. Tratar `Player.Listener.onPlayerError` e apresentar a ilustração em caso de falha.
7. Nunca manter o frame ou o vídeo do passo anterior após uma falha de carregamento.

### Critérios de aceite

- Percorrer todos os passos de Acorda e conferir imagem/vídeo correspondente a cada nome.
- Avançar e voltar várias vezes sem vídeo congelado ou URI anterior.
- Testar pausa, retomada, segundo plano e mudança de orientação.
- Verificar fallback visual de `00126` e `00127`.
- Simular falha de mídia e confirmar que a ilustração aparece.
- Não criar vazamento de players nem manter áudio após sair da sessão.

## Prioridade 3 — Perfil salvo sem regenerar o plano

### Sintoma

Ao editar perfil ou equipamentos em Ajustes, o treino da Home não muda. O botão informa **Salvar e regenerar plano**, mas o plano permanece igual.

### Causa confirmada

Em `app/src/main/java/com/pessoal/forja/ui/OnboardingScreen.kt`, o botão final chama:

```kotlin
onSave(profile, !editing)
```

Durante a edição em Ajustes, `editing` é `true`; assim, `regeneratePlan` chega como `false`. `GymRepository.saveProfile` salva o perfil, mas não regenera o plano. O recarregamento do Dashboard no `MainViewModel` está correto quando a regeneração realmente ocorre.

Existe uma segunda falha em `app/src/main/java/com/pessoal/forja/data/PlanGenerator.kt`:

- `allowed.ifEmpty { exercises }` readmite o catálogo completo quando não há opção compatível.
- `fallbackByGroup` também usa o catálogo completo.
- `matchesEquipment` libera todos os exercícios quando a seleção está vazia.
- Equipamentos não classificados podem passar pelo filtro.

Objetivo altera séries e repetições. Nível e equipamentos devem alterar os exercícios escolhidos.

### Correção planejada

1. Fazer o fluxo de edição enviar `regeneratePlan = true`.
2. Atualizar o Dashboard somente depois que a regeneração terminar.
3. Remover fallbacks que violem os equipamentos selecionados.
4. Permitir fallback de nível somente dentro do conjunto compatível com os equipamentos.
5. Quando faltar exercício de um grupo, preencher com grupos compatíveis ou reduzir a seleção; nunca usar equipamento desmarcado.
6. Definir seleção vazia como somente exercícios de peso corporal/sem equipamento.
7. Revisar o mapeamento dos equipamentos desconhecidos antes de torná-los elegíveis.
8. Exibir confirmação antes de substituir edições manuais do plano atual.
9. Impedir que a regeneração deixe uma sessão em andamento órfã; bloquear com orientação ou exigir confirmação explícita.

### Critérios de aceite

- Remover banco ou máquina do perfil elimina esses equipamentos do novo plano.
- Alterar nível muda a seleção dentro das opções compatíveis.
- Alterar objetivo muda séries/repetições conforme as regras existentes.
- Planos de 3, 4, 5 e 6 dias continuam completos.
- A Home mostra o novo plano após salvar em Ajustes.
- O onboarding inicial continua gerando o primeiro plano.
- O usuário é avisado antes de perder edições manuais.

## Dívida técnica relacionada

### Restauração de Treino Rápido

`GymRepository.activeWorkout()` retorna `null` quando `planDao.getDay(session.planDayId)` não encontra um dia. Treino Rápido usa `planDayId = 0`; portanto, uma sessão rápida em andamento não é restaurável após reabrir o app.

Depois dos três bloqueadores, revisar a restauração para reconstruir sessões rápidas a partir de `workout_sessions` e `set_records`, sem exigir `plan_days`. Adicionar teste de reabertura e preservar o comportamento atual das sessões do plano.

### Testes e validação

Não existem fontes em `app/src/test` ou `app/src/androidTest`. O lint 1.6.0 terminou com 20 avisos não bloqueantes. Esses avisos não precisam ser misturados ao hotfix, salvo quando afetarem diretamente os arquivos alterados.

## Testes a adicionar

### Testes unitários do gerador

Criar uma matriz cobrindo:

- Cada equipamento removido nunca reaparece por fallback.
- Seleção vazia usa somente peso corporal/sem equipamento.
- Níveis iniciante, intermediário e avançado.
- Objetivos e suas séries/repetições.
- Geração de 3, 4, 5 e 6 dias.
- Conjuntos pequenos de exercícios sem violação dos filtros.

### Testes de integração e aparelho

- Editar perfil em Ajustes regenera o plano persistido e atualiza a Home.
- Uma sessão ativa não é perdida silenciosamente pela regeneração.
- Treino Rápido é restaurado após reabertura quando essa dívida for corrigida.
- Rotina Acorda troca de mídia em todos os passos, inclusive ao voltar.
- Controles de alongamento permanecem acessíveis com texto longo e tela pequena.

## Sequência de entrega

1. Criar backup/commit antes das alterações de código.
2. Corrigir o layout da sessão de alongamento e compilar.
3. Corrigir o player e validar Acorda em aparelho.
4. Corrigir regeneração e filtros do plano, com testes.
5. Revisar a restauração de Treino Rápido.
6. Atualizar para `versionCode = 8` e `versionName = "1.6.1"` somente após as correções.
7. Executar:

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```

8. Validar o APK e registrar caminho, tamanho e SHA-256 no handoff.
9. Atualizar `README.md`, `CHANGELOG.md`, `docs/ROADMAP.md`, `docs/ARCHITECTURE.md` e `docs/HANDOFF.md`.
10. Criar commit das correções e backup compactado fora do projeto; sincronizar o backup com `gdrive:Projetos/MeuHomeGym` conforme o `AGENTS.md`.
11. Instalar a atualização por cima com `adb install -r app/build/outputs/apk/debug/app-debug.apk`. Não limpar dados para estas correções.

## Referências

- `app/src/main/java/com/pessoal/forja/ui/StretchSessionScreen.kt`
- `app/src/main/java/com/pessoal/forja/ui/Components.kt`
- `app/src/main/java/com/pessoal/forja/ui/OnboardingScreen.kt`
- `app/src/main/java/com/pessoal/forja/ui/ForjaApp.kt`
- `app/src/main/java/com/pessoal/forja/MainViewModel.kt`
- `app/src/main/java/com/pessoal/forja/data/PlanGenerator.kt`
- `app/src/main/java/com/pessoal/forja/data/GymRepository.kt`
- `app/src/main/java/com/pessoal/forja/media/StretchMedia.kt`
- `app/src/main/assets/stretches/stretches.json`
