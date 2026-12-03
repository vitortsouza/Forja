# Dados da extração do Bend

Conteúdo proprietário do Bend, obtido para uso pessoal local. Não redistribuir.

## Arquivos

- `bend_resources.json`: 257 exercícios e 100 rotinas com textos EN/PT-BR extraídos de `resources.arsc` do APK 7.8.0.
- `bend_public.json`: 100 rotinas e 199 exercícios capturados das páginas públicas de `bend.com`.
- `media_manifest.json`: inventário das imagens e dos vídeos baixados.
- `catalog_v2.json`: catálogo pronto para migração do app.
- `media/images/`: 199 ilustrações.
- `media/videos/`: 197 vídeos.

A pasta `media/` está no `.gitignore` e não deve ser publicada.

## Como regenerar

Pré-requisitos: `aapt2` do Android SDK, Python 3, acesso à internet e o arquivo `bend_public.json` já capturado.

```bash
# 1. Gerar os textos a partir da saída do aapt2
python3 tools/bend_extract.py parse --base res_base.txt --pt res_pt.txt

# 2. Baixar imagens e vídeos públicos
python3 tools/bend_extract.py download

# 3. Montar o catálogo
python3 tools/bend_extract.py build
```

O crawl de `bend_public.json` não está incluído. Ele foi feito a partir de `https://bend.com/sitemap.xml`, decodificando os dados Next.js das páginas de rotina. O arquivo atual tem 100 rotinas e 199 exercícios.

## Limitações conhecidas

- Não há vídeo público para `00126` (Single Arm Doorway Stretch) e `00127` (Doorway Stretch); ambos têm ilustração.
- 58 exercícios dos recursos do APK não aparecem nas rotinas públicas atuais e não têm mídia pública.
- Os textos vêm do APK e podem conter erros de digitação, como "Giro de Ombos". Corrija apenas na camada de exibição se necessário.
- Os títulos "Full Body" e "Expert" aparecem duas vezes nas rotinas públicas. O script mapeia as ocorrências em ordem para os IDs de rotina do APK.

## Licenciamento

Uso pessoal local. Não redistribua o catálogo, as imagens ou os vídeos. Consulte `docs/BEND_MIGRATION.md` antes de embutir a mídia no APK.
