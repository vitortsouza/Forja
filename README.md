# MeuHomeGym

Aplicativo Android offline para treino em casa com halteres, banco e cardio. Substitui o BeFit no uso pessoal, sem login, anúncios ou assinatura.

## Recursos

- Biblioteca com 295 exercícios (PT-BR), busca por nome, músculo ou equipamento, filtros por grupo e favoritos.
- Detalhe do exercício com instruções passo a passo, dicas, músculos trabalhados, exercícios similares e vídeo local.
- Plano automático de 6 semanas com divisão por grupo muscular e progressão de ciclo.
- Registro por série: carga (kg), repetições ou tempo, tipo de série (normal, aquecimento, drop, falha), RPE e observações.
- Pré-preenchimento de carga e repetições com base na última série do mesmo exercício.
- Timer de descanso configurável (30/60/90/120 s) com serviço em primeiro plano, notificação e alerta sonoro/vibração.
- Histórico detalhado por sessão, com séries, volume e duração.
- Progresso com total de treinos, séries, volume semanal e recordes pessoais (PRs).
- Backup e restauração completos em JSON.
- Download único de imagens e vídeos para uso offline.

## Requisitos

- Android 7.0 (API 24) ou superior.
- JDK 17.
- Android SDK com `local.properties` apontando para `sdk.dir`.

## Compilar

```bash
./gradlew assembleDebug
```

APK gerado em `app/build/outputs/apk/debug/app-debug.apk`.

## Dados e mídia

O catálogo fica em `app/src/main/assets/exercises/exercises.json`. Ele combina os 57 exercícios locais originais (elegíveis ao gerador de plano) com metadados do BeFit (248 exercícios), mantendo o gerador de plano atual.

As imagens e vídeos são remotos. Em **Ajustes > Biblioteca offline**, o app baixa tudo uma vez para `filesDir/exercise_media`. O download usa WorkManager, exige rede e pode ser cancelado. Depois disso, a biblioteca funciona sem internet.

Ilustrações locais: Everkinetic / Bryl Lim, CC BY-SA 4.0.

## Backup

**Ajustes > Backup > Exportar** grava um JSON com exercícios, plano, sessões, séries, favoritos e configurações. **Importar** substitui os dados atuais.

## Aviso

O catálogo e a mídia derivam do aplicativo BeFit e são usados apenas para uso pessoal local. Não redistribua esses arquivos.

## Estrutura

```
app/src/main/java/com/pessoal/meuhomegym/
  MainActivity.kt          entrada e permissão de notificação
  MainViewModel.kt         estado de UI, treino ativo, timer
  data/                    Room, catálogo, repositório, backup, gerador de plano
  media/                   download offline e resolução de mídia
  service/                 serviço do timer de descanso
  ui/                      telas Compose
docs/                      arquitetura e handoff
```

Consulte `docs/ARCHITECTURE.md` e `docs/HANDOFF.md` para continuidade.
