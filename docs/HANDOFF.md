# Handoff

## Estado atual

P0, P1 e P2 concluídos e compilando (`./gradlew assembleDebug`). Versão 1.4.0 (versionCode 5) instalada no aparelho via adb. Nenhum teste instrumentado ou emulador foi executado; a validação foi de compilação e instalação.

## O que foi entregue

1. Catálogo offline com 295 exercícios em `app/src/main/assets/exercises/exercises.json` (248 BeFit + 57 locais; 57 elegíveis ao plano).
2. Room schema v3 com migrações 1 → 2 e 2 → 3, favoritos, perfil e tabelas de alongamento.
3. Biblioteca, detalhe, favoritos, busca e filtros.
4. Registro por série com carga, reps/tempo, tipo, RPE e observações.
5. Timer de descanso configurável em serviço de primeiro plano.
6. Histórico detalhado e tela de progresso com PRs e volume semanal.
7. Backup/restauração JSON.
9. Download offline de mídia via WorkManager.
10. Correção de conclusão indevida de treino sem séries.
11. Onboarding com perfil (objetivo, nível, dias, equipamentos, lesões etc.); plano gerado por equipamento/nível/objetivo. Linha de objetivos com scroll horizontal.
12. Editor de plano: séries/reps/descanso por exercício, trocar, remover e adicionar exercícios.
13. Evolução por exercício: melhor carga, 1RM estimado (Epley), volume, gráfico por sessão e séries recentes.
14. **P2 — Alongamento (Bend):** 257 alongamentos + 100 rotinas PT-BR em `assets/stretches/stretches.json`; aba "Alongar" com filtros por área, busca, detalhes, sessões recentes e streak; player com countdown por posição, pausa/anterior/pular; suporte a rotinas personalizadas no repositório.
15. **P2 — CSV:** exportação de treinos (por série) e alongamentos em Ajustes, separador `;`.
16. **P2 — Widget:** `widget/ForjaWidgetProvider.kt` (RemoteViews, sem Glance) abre o app com `MainActivity.EXTRA_START_WORKOUT`; `ForjaApp(autoStartWorkout)` inicia o próximo treino após o load.

## Pontos de atenção

- **Renomeação (1.2.0):** o app passou a ser **Forja** com `applicationId` `com.pessoal.forja`. Instalar por cima do antigo não funciona; exporte o backup no app antigo, desinstale, instale o novo e importe.
- **Migração:** validar em aparelho com banco v1 real. A migração assume o schema v1 do commit inicial. Testar: abrir app antigo, criar treino, atualizar APK, abrir.
- **Índice único de slug:** o catálogo local pode ter nomes duplicados no banco antigo. A reconciliação evita conflito mantendo o slug `legacy-<id>`, mas o exercício duplicado continua visível na biblioteca.
- **Mídia:** o download depende dos servidores do BeFit. Se as URLs expirarem, o app continua funcional com ilustrações locais e placeholders.
- **Notificações:** a permissão `POST_NOTIFICATIONS` é solicitada na primeira abertura (Android 13+). Se negada, o timer ainda funciona, mas sem notificação visível.
- **Serviço em primeiro plano:** usa `specialUse`; a Play Store exigiria justificativa, mas o app é pessoal.
- **Backup:** a importação substitui todos os dados; a UI pede confirmação antes.
- **Alongamentos (Bend):** conteúdo proprietário extraído das strings do APK apenas para uso pessoal local. A composição das rotinas (quais exercícios entram em cada) e a área de cada exercício são **heurísticas por nome** (`tools/generate_stretches.py`), pois o Bend guarda esses metadados no Firestore e os assets de mídia são criptografados. Não redistribuir. O timer de alongamento roda no ViewModel (para se o processo morrer), diferente do timer de descanso que usa serviço.
- **Widget:** não mostra o título do próximo treino (texto estático); atualização dinâmica ficaria para iteração futura.

## Próximos passos sugeridos (P3)

- Modo "tudo embarcado": incluir mídia no APK final (Opção B).
- UI para criar/editar rotinas personalizadas de alongamento (repositório pronto).
- Lembretes de alongamento e restauração de streak (como no Bend).
- Widget dinâmico com título do próximo treino.
- Timer de alongamento em serviço de primeiro plano (sobreviver a process death).

## Comandos úteis

```bash
./gradlew assembleDebug
./gradlew clean assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Arquivos-chave

- `MainViewModel.kt`: todo o estado de UI e ações.
- `data/GymRepository.kt`: regras de negócio.
- `data/ExerciseCatalog.kt`: carga e reconciliação do catálogo.
- `data/AppDatabase.kt`: schema e migração.
- `service/RestTimerService.kt`: timer em background.
- `ui/WorkoutScreen.kt`: registro de séries.
