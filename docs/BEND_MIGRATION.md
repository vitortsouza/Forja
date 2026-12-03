# Migração dos alongamentos para o catálogo real do Bend

Data da extração: 2026-12-03. Base: Bend 7.8.0 (versionCode 215), pacote `com.bowerydigital.bend`, mais páginas públicas de `bend.com`. Uso pessoal local; não redistribuir o conteúdo do Bend.

**Status:** migração concluída na versão 1.6.0. O app usa o catálogo versionado, os passos reais e a mídia embarcada descritos neste documento. As seções sobre o modelo antigo registram o estado anterior à migração.

## Resultado da extração

Arquivos de trabalho em `tools/bend_data/`:

- `bend_resources.json`: 257 exercícios e 100 rotinas com nome, dicas, modificações e instruções em inglês e português, extraídos de `resources.arsc`.
- `bend_public.json`: 100 rotinas públicas e 199 exercícios com página pública, incluindo ordem real, duração por exercício, IDs e ilustrações.
- `media_manifest.json`: inventário do que foi baixado.
- `catalog_v2.json`: catálogo pronto para o Forja, com 257 alongamentos, 100 rotinas e 1.239 passos de rotina.
- `media/images/`: 199 ilustrações, 15 MB.
- `media/videos/`: 197 vídeos, 82 MB.

Números importantes:

- 199 exercícios têm ilustração.
- 197 exercícios têm vídeo.
- 2 exercícios têm apenas ilustração: `00126` Single Arm Doorway Stretch e `00127` Doorway Stretch. Não há vídeo público para eles.
- 58 exercícios dos recursos do APK não aparecem nas rotinas públicas atuais. Eles não têm mídia pública e não são usados pelas 100 rotinas novas.
- As rotinas reais usam durações de 15, 30, 45, 60, 120, 180 e 240 segundos. A rotina "Acorda" (Wake Up), por exemplo, tem 8 passos, incluindo repetição do primeiro exercício, com durações diferentes por passo.
- Os títulos das rotinas públicas têm duas duplicatas: "Full Body" e "Expert". O script mapeia a primeira ocorrência para o menor ID de rotina do APK e a segunda para o próximo ID. Isso preserva os IDs `routine-1` a `routine-100` já usados pelo app.

## Por que o modelo atual não serve

O app atual tem:

- `StretchEntity` sem campos de mídia, `bendId` ou instruções.
- `StretchRoutineEntity` com `holdSeconds` global e `stretchIds` como lista de IDs. Isso não representa durações diferentes por passo.
- `StretchCatalog.ensureLoaded` que só insere quando `dao.count() == 0`. Uma atualização de catálogo não chega a instalações existentes.
- `StretchMedia.match` com regras fuzzy que escolhem um exercício da biblioteca de força. É a origem das demonstrações erradas.
- `StretchHomeScreen` e `StretchSessionScreen` recebem um `ExerciseEntity` como demonstração, não a mídia do alongamento.

O catálogo novo elimina a necessidade de adivinhar equivalentes: cada alongamento tem ID e mídia próprios.

## Modelo de dados proposto

### StretchEntity

Adicionar colunas:

```kotlin
val bendId: String = "",
val instructions: String = "",
val imageAsset: String? = null,
val videoAsset: String? = null
```

- `bendId`: ID público com sufixo quando existir, por exemplo `00009a`. Serve para rastrear a origem e resolver mídia.
- `instructions`: texto passo a passo que já existe no APK e hoje não é exibido.
- `imageAsset` e `videoAsset`: caminhos relativos a `assets/`, por exemplo `stretches/media/images/image_00002_b9id2g.png` e `stretches/media/videos/video_00002a.mp4`.

### StretchRoutineEntity

Adicionar uma coluna `steps` em texto JSON, mantendo `stretchIds` e `holdSeconds` por compatibilidade:

```json
[
  {"stretchId": 2, "bendId": "00002", "seconds": 60},
  {"stretchId": 3, "bendId": "00003", "seconds": 30}
]
```

Motivos para usar JSON em vez de uma tabela nova:

- A migração é menor: uma coluna `TEXT NOT NULL DEFAULT ''`.
- As rotinas embutidas são somente leitura.
- Rotinas personalizadas continuam funcionando com `stretchIds` e `holdSeconds` quando `steps` estiver vazio.

Se o app passar a editar passos individualmente, migrar para uma tabela `stretch_routine_steps` passa a valer a pena. Para esta entrega, a coluna JSON é suficiente.

### Room

- Subir a versão do banco de 3 para 4.
- Migração: `ALTER TABLE stretches ADD COLUMN ...` e `ALTER TABLE stretch_routines ADD COLUMN steps TEXT NOT NULL DEFAULT ''`.
- Não apagar sessões, histórico ou rotinas personalizadas.
- Testar a migração com um banco v3 real, incluindo uma rotina personalizada e uma sessão de alongamento.

## Atualização de catálogo em instalações existentes

O ponto mais crítico. `ensureLoaded` atual nunca atualiza um banco já populado. Implementar:

1. Ler `version` do JSON (o catálogo novo usa `version: 2`).
2. Guardar a versão aplicada em `SharedPreferences` ou em uma tabela pequena `catalog_meta`.
3. Se a versão armazenada for menor que a do JSON:
   - Inserir ou atualizar os 257 alongamentos embutidos com `REPLACE`/`UPSERT`.
   - Remover apenas rotinas embutidas antigas (`isCustom = 0`) e inserir as 100 novas.
   - Nunca remover rotinas personalizadas.
4. Preservar rotinas personalizadas. Se uma rotina personalizada apontar para um ID que deixou de existir, filtrar o passo na leitura em vez de quebrar a tela.

Cuidado com `OnConflictStrategy.REPLACE` em `stretch_routines`: ele pode apagar uma rotina personalizada se o ID colidir. Usar IDs embutidos `routine-1` a `routine-100` e IDs personalizados `custom-*`; a atualização deve excluir explicitamente apenas `isCustom = 0`.

## Mídia

### Onde colocar

Copiar:

```bash
mkdir -p app/src/main/assets/stretches/media
cp -r tools/bend_data/media/images app/src/main/assets/stretches/media/
cp -r tools/bend_data/media/videos app/src/main/assets/stretches/media/
```

O JSON já referencia os caminhos `stretches/media/...`.

Não versionar a mídia no Git. `tools/bend_data/media/` já está no `.gitignore`. Para uma instalação limpa, rodar o script de extração antes de compilar. A pasta `app/src/main/assets/stretches/media/` também deve ficar fora do Git ou o repositório precisa ser privado; o conteúdo é proprietário do Bend.

### Como exibir

Criar um resolvedor próprio, por exemplo `media/StretchMediaAssets.kt`:

- Imagem: se `imageAsset` existir, usar `file:///android_asset/<path>` com Coil; senão usar `imageUrl` remota, se houver.
- Vídeo: se `videoAsset` existir, usar `asset:///<path>` com ExoPlayer/Media3; senão usar `videoUrl` remota, se houver.
- Se o player não aceitar `asset://`, usar `AssetDataSource` do Media3 ou copiar o arquivo para `cacheDir` na primeira reprodução. Testar em aparelho real.
- Vídeo em loop, sem áudio, como já acontece na biblioteca de força.

Substituir o uso de `ExerciseThumbFor` nos alongamentos por um componente `StretchThumb`/`StretchVideo` que aceite `StretchEntity`. Não criar um `ExerciseEntity` falso: isso mistura dois catálogos e volta a causar mapeamentos errados.

### Exercícios sem vídeo

- `00126` e `00127`: mostrar a ilustração e um rótulo discreto "Ilustração". Nunca mostrar player quebrado.
- Os 58 exercícios sem mídia pública: manter as linhas para compatibilidade, mas esconder do seletor de novas rotinas ou mostrar apenas texto. As 100 rotinas novas não os usam.

### Tamanho

O conjunto tem cerca de 95 MB (15 MB de imagens + 82 MB de vídeos). O APK atual tem cerca de 20 MB; o APK final pode chegar a ~115 MB.

Opções:

1. Embutir os arquivos originais. Mais simples, offline garantido, APK grande.
2. Recomprimir os vídeos para 720p ou 540p, sem áudio. Os vídeos são 1080p a ~260 kbps; a economia não é proporcional à resolução, mas deve reduzir para 35–55 MB. Exemplo:

```bash
ffmpeg -i input.mp4 -vf scale=-2:720 -c:v libx264 -crf 28 -preset slow -an output.mp4
```

3. Manter URLs remotas e baixar uma vez em Ajustes. Menor APK, mas depende dos servidores do Bend e piora a primeira execução offline.

Recomendação: embutir, com uma etapa opcional de recompressão para 720p. Medir o APK e a qualidade em tela cheia antes de decidir. Como o app é pessoal, 115 MB não é bloqueante.

## Rotinas e timer

### Leitura

Adicionar em `GymRepository` algo como:

```kotlin
data class StretchStep(val stretch: StretchEntity, val seconds: Int)

suspend fun routineSteps(routine: StretchRoutineEntity): List<StretchStep>
```

- Se `steps` não estiver vazio, desserializar e resolver cada `stretchId`.
- Senão, usar `stretchIds` e aplicar `holdSeconds` a todos os passos, preservando rotinas personalizadas antigas.

### Sessão

`StretchSessionUi` precisa carregar a duração do passo atual, não um `holdSeconds` único. Opções:

- `steps: List<StretchStepUi>` com `stretch`, `seconds` e `bendId`.
- Ou manter `stretches` e adicionar `secondsByIndex: List<Int>`.

Ao avançar, voltar ou pular, usar a duração do passo de destino. O contador regressivo deve reiniciar com o valor correto. O bip continua por troca de posição.

Critérios:

- "Acorda" respeita 30/30/60/30/30/30/30/30.
- Rotinas com passos de 120/180/240 segundos funcionam.
- Pausa, anterior, pular e concluir não perdem o índice.
- Rotina personalizada antiga continua com duração global.
- Sessão concluída grava a quantidade correta de passos.

## UI

### Detalhe do alongamento

- Mostrar ilustração ou vídeo do próprio Bend.
- Mostrar `instructions` (novo), `tips` e `modifications`.
- Remover o texto "Toque na imagem para ver a demonstração em vídeo" quando a mídia já estiver visível; manter um botão explícito de reprodução.
- Em caso de imagem apenas, mostrar "Ilustração" e não prometer vídeo.

### Sessão

- Mostrar a mídia do passo atual.
- Exibir nome, área, tempo restante e progresso.
- Se o passo tiver vídeo, reproduzir em loop; se não, ilustração.
- Evitar autoplay de vídeo em todas as telas ao mesmo tempo; liberar o player ao sair.

### Remoção do código antigo

- Apagar `media/StretchMedia.kt` e todos os imports/chamadas.
- Remover o parâmetro `demo: ExerciseEntity?` de `StretchHomeScreen` e `StretchSessionScreen`.
- Não manter regras fuzzy como fallback: elas são a causa do problema atual.

## Script de extração

`tools/bend_extract.py` tem três etapas:

```bash
# A partir de duas saídas de aapt2 dump resources (EN e PT-BR)
python3 tools/bend_extract.py parse --base res_base.txt --pt res_pt.txt

# Baixa ilustrações e vídeos públicos para tools/bend_data/media
python3 tools/bend_extract.py download

# Gera tools/bend_data/catalog_v2.json
python3 tools/bend_extract.py build
```

`bend_public.json` precisa ser capturado das páginas públicas de `bend.com` (sitemap com 100 rotinas). O arquivo já está em `tools/bend_data/`; o script não recria o crawl.

## Riscos e decisões em aberto

1. **Tamanho do APK:** 115 MB é aceitável para uso pessoal? Se não, recomprimir para 720p ou usar download sob demanda.
2. **Player com `asset://`:** validar no Media3 1.3.1. Se falhar, usar `AssetDataSource` ou cópia para cache.
3. **Catálogo com 58 exercícios sem mídia:** esconder, manter em seção "extras" ou remover. Recomendação: manter para compatibilidade e esconder do seletor.
4. **Textos com erros do APK:** nomes como "Giro de Ombos" e "Flexão de Pescoçõ" vêm da fonte. Criar um arquivo de correções de exibição se o texto for corrigido, sem alterar a extração bruta.
5. **Migração irreversível:** exportar backup do app antes de instalar a versão com Room v4. Testar em um banco v3 copiado.
6. **Licenciamento:** não publicar a mídia nem o catálogo derivado. Uso pessoal local.

## Critérios de aceite

- Catálogo carrega 257 alongamentos e 100 rotinas; 199 com imagem e 197 com vídeo.
- Nenhuma chamada a `StretchMedia.match` permanece.
- Abrir "Acorda" mostra o vídeo ou a ilustração correta em cada passo.
- As 100 rotinas têm passos válidos, com IDs existentes e durações > 0.
- `00126` e `00127` mostram ilustração, sem erro de player.
- Sessão de uma rotina longa respeita durações de 120/180/240 segundos.
- Rotina personalizada criada antes da migração continua abrindo.
- Atualização de uma instalação com catálogo antigo aplica a versão 2 sem duplicar linhas nem apagar histórico.
- APK instala e abre offline; imagens e vídeos funcionam em modo avião.
- Tamanho final e tempo de instalação medidos e registrados no handoff.

## Ordem de implementação

1. Backup do repositório e do banco do aparelho.
2. Adicionar campos, migração Room v3 → v4 e teste de migração.
3. Atualizar `StretchCatalog` com versão e upsert.
4. Copiar mídia e criar o resolvedor de assets.
5. Trocar as telas de alongamento para usar a mídia própria.
6. Trocar o timer para duração por passo.
7. Remover `StretchMedia` e código morto.
8. Rodar os critérios de aceite, medir APK e atualizar `README.md`, `HANDOFF.md` e `ROADMAP.md`.
