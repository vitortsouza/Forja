# Handoff

## Estado atual

P0 e P1 concluídos e compilando (`./gradlew assembleDebug`). Nenhum teste instrumentado ou emulador foi executado; a validação foi apenas de compilação.

## O que foi entregue

1. Catálogo offline com 295 exercícios em `app/src/main/assets/exercises/exercises.json` (248 BeFit + 57 locais; 57 elegíveis ao plano).
2. Room schema v2 com migração 1 → 2, favoritos e perfil.
3. Biblioteca, detalhe, favoritos, busca e filtros.
4. Registro por série com carga, reps/tempo, tipo, RPE e observações.
5. Timer de descanso configurável em serviço de primeiro plano.
6. Histórico detalhado e tela de progresso com PRs e volume semanal.
7. Backup/restauração JSON.
9. Download offline de mídia via WorkManager.
10. Correção de conclusão indevida de treino sem séries.
11. Onboarding com perfil (objetivo, nível, dias, equipamentos, lesões etc.); plano gerado por equipamento/nível/objetivo.
12. Editor de plano: séries/reps/descanso por exercício, trocar, remover e adicionar exercícios.
13. Evolução por exercício: melhor carga, 1RM estimado (Epley), volume, gráfico por sessão e séries recentes.

## Pontos de atenção

- **Renomeação (1.2.0):** o app passou a ser **Forja** com `applicationId` `com.pessoal.forja`. Instalar por cima do antigo não funciona; exporte o backup no app antigo, desinstale, instale o novo e importe.
- **Migração:** validar em aparelho com banco v1 real. A migração assume o schema v1 do commit inicial. Testar: abrir app antigo, criar treino, atualizar APK, abrir.
- **Índice único de slug:** o catálogo local pode ter nomes duplicados no banco antigo. A reconciliação evita conflito mantendo o slug `legacy-<id>`, mas o exercício duplicado continua visível na biblioteca.
- **Mídia:** o download depende dos servidores do BeFit. Se as URLs expirarem, o app continua funcional com ilustrações locais e placeholders.
- **Notificações:** a permissão `POST_NOTIFICATIONS` é solicitada na primeira abertura (Android 13+). Se negada, o timer ainda funciona, mas sem notificação visível.
- **Serviço em primeiro plano:** usa `specialUse`; a Play Store exigiria justificativa, mas o app é pessoal.
- **Backup:** a importação substitui todos os dados; a UI pede confirmação antes.

## Próximos passos sugeridos (P2)

- Modo "tudo embarcado": incluir mídia no APK final.
- Widget ou atalho para iniciar o próximo treino.
- Exportação CSV.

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
