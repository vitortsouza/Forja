# Changelog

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
