# Correções da versão 1.6.1

## Estado

A versão 1.6.1 está implementada com `versionCode = 8` e `versionName = "1.6.1"`. O banco continua na versão 6, sem migração nova. O catálogo de alongamentos permanece na versão 2 e não foi alterado.

A validação automatizada passou. A validação manual em aparelho ainda é necessária para os cenários de mídia descritos abaixo.

## Contexto

A instalação limpa da 1.6.0 confirmou três defeitos de código:

1. Textos longos empurravam os controles da sessão de alongamento para fora da tela.
2. O vídeo ficava preso no primeiro passo da rotina Acorda.
3. Salvar o perfil em Ajustes não regenerava o plano e o gerador podia readmitir equipamentos desmarcados.

Limpar dados não corrigia esses problemas porque as causas estavam no código. A nova atualização não exige limpeza de dados.

## Correções aplicadas

### Sessão de alongamento

Arquivo: `app/src/main/java/com/pessoal/forja/ui/StretchSessionScreen.kt`.

- Cabeçalho e progresso ficam fixos no topo.
- Apenas o conteúdo central rola, com `weight(1f)` e `verticalScroll`.
- Os controles inferiores ficam fixos e visíveis: Anterior, Pausar/Continuar e Pular exercício/Concluir rotina.
- Removidos os espaçadores elásticos que empurravam os controles.
- A mídia usa 128 dp e o timer circular usa 144 dp.
- Nome do alongamento usa no máximo duas linhas.
- Adaptações e dicas são normalizadas apenas para exibição, com no máximo três linhas cada.
- O botão **Ver instruções completas** abre o diálogo com o texto integral.
- Nenhum texto do catálogo foi alterado.

### Player de vídeo

Arquivo: `app/src/main/java/com/pessoal/forja/ui/Components.kt`.

- O bloco `update` do `AndroidView` agora atribui o player atual à `PlayerView`.
- Ao trocar a URI, o player anterior é removido da view antes da nova atribuição.
- O player continua sendo liberado no `DisposableEffect`.
- `Player.Listener.onPlayerError` aciona o fallback.
- `StretchMediaPanel` usa estado por alongamento e exibe a ilustração quando o vídeo falha.
- O vídeo do passo anterior não permanece visível após erro.

O catálogo já estava correto. A rotina Acorda possui vídeos distintos por passo; 197 valores de `videoAsset` são únicos, nenhum arquivo está ausente e os alongamentos 00126 e 00127 usam imagem.

### Regeneração do plano

Arquivo: `app/src/main/java/com/pessoal/forja/ui/OnboardingScreen.kt`.

- O botão final chama `onSave(profile, true)` no onboarding inicial.
- Na edição, abre o diálogo **Regenerar treinos?**.
- O diálogo avisa que o perfil será salvo e os treinos A–F serão recriados, substituindo edições manuais.
- A confirmação chama `onSave(profile, true)`.
- O rótulo antigo da bicicleta é normalizado para o valor atual.

Arquivo: `app/src/main/java/com/pessoal/forja/data/PlanGenerator.kt`.

- Removido o fallback para o catálogo completo quando não há exercício compatível.
- O fallback de nível ocorre apenas dentro do conjunto permitido por equipamento.
- Dias vazios recebem um exercício compatível, mantendo planos de 3 a 6 dias preenchidos.
- Seleção vazia significa somente peso corporal.
- Peso corporal continua permitido junto com outros equipamentos.
- O mapeamento cobre halteres, banco, barra/anilha, elásticos, máquinas, kettlebell, esteira, bicicleta e corda.
- Equipamentos não mapeados são excluídos.
- O valor padrão de equipamentos em `UserProfileEntity` passou para `"Halteres,Banco,Esteira,Bicicleta,Corda"`.

### Séries extras e Treino Rápido

Arquivos: `MainViewModel.kt`, `data/Daos.kt` e `data/GymRepository.kt`.

- `+ Série` agora persiste um placeholder em `set_records`; a série extra sobrevive ao fechamento do app.
- `countSets` conta somente séries concluídas; `countAllSets` conta placeholders e concluídas.
- A finalização usa o maior total entre plano, sessão e séries registradas.
- `activeWorkout()` reconstrói Treino Rápido a partir de `workout_sessions` e `set_records`, sem exigir um dia do plano.
- A restauração combina séries planejadas e séries salvas, preservando extras e numeração.

## Testes

Arquivo novo: `app/src/test/java/com/pessoal/forja/data/PlanGeneratorTest.kt`.

Cobertura atual:

- Geração de 3, 4, 5 e 6 dias sem dias vazios.
- Equipamento removido não retorna por fallback.
- Seleção vazia usa somente peso corporal.
- Rótulo legado de bicicleta continua aceito.
- Objetivo altera séries e repetições.

Comandos executados:

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```

Resultados:

- Testes unitários: 5 testes, BUILD SUCCESSFUL.
- Lint: BUILD SUCCESSFUL, sem erros bloqueantes.
- Build: BUILD SUCCESSFUL.
- APK: `app/build/outputs/apk/debug/app-debug.apk`.
- Tamanho: 52.345.345 bytes.
- SHA-256: `32e66a07d7005c1e2ab3dfe283da6425bae655a97619ca801f6e5b9d03295346`.
- `unzip -t`: sem erros.
- O APK contém 396 arquivos em `assets/stretches/media/`.

## Validação manual pendente

Executar em aparelho:

1. Abrir a rotina Acorda e percorrer todos os passos, avançando e voltando.
2. Confirmar que cada passo mostra o vídeo correspondente.
3. Testar pausa, retomada, segundo plano e mudança de orientação.
4. Testar os alongamentos 00126 e 00127, que usam imagem.
5. Simular falha de mídia e confirmar o fallback para ilustração.
6. Abrir um alongamento com texto longo em tela pequena e confirmar que os controles permanecem acessíveis.
7. Editar o perfil em Ajustes, remover um equipamento e confirmar a regeneração e a atualização da Home.
8. Confirmar que o equipamento removido não aparece no plano novo.
9. Iniciar Treino Rápido, fechar o app e confirmar a restauração.
10. Adicionar uma série extra, fechar o app e confirmar que a série permanece.

## Instalação

Instalar por cima da versão anterior:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Não é necessário limpar dados, desinstalar ou reinstalar para estas correções.

Se o catálogo de alongamentos estiver vazio ou antigo, exporte um backup e use **Configurações do Android > Apps > Forja > Armazenamento > Limpar dados**, abrindo o app em seguida. Essa limpeza é independente das correções da 1.6.1.

## Referências

- `app/src/main/java/com/pessoal/forja/ui/StretchSessionScreen.kt`
- `app/src/main/java/com/pessoal/forja/ui/Components.kt`
- `app/src/main/java/com/pessoal/forja/ui/OnboardingScreen.kt`
- `app/src/main/java/com/pessoal/forja/MainViewModel.kt`
- `app/src/main/java/com/pessoal/forja/data/PlanGenerator.kt`
- `app/src/main/java/com/pessoal/forja/data/GymRepository.kt`
- `app/src/main/java/com/pessoal/forja/data/Daos.kt`
- `app/src/main/assets/stretches/stretches.json`
