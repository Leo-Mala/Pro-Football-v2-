# Auditoria técnica — 07/12/2026
Base main 5ae21a65cfa39f8498ef12c4ef0e6f0c68e44717; PR #1. Revisão de árvore e principais módulos, não auditoria exaustiva linha por linha. Caminhos relativos a app/src/main/java/com/example/.

| Gravidade | Evidência / problema | Ação |
|---|---|---|
| P0 | data/database.kt e data/local/SlotDatabaseFactory.kt: migrações 14→15→16→17; fallback destrutivo removido no PR; versões 1–13 sem caminho comprovado | Recuperar schemas reais, testar Room completo; nunca inventar schema |
| P0 | ui/viewmodel/SaveManagerViewModel.kt: importação substitui dados em transação; coleções ausentes eram tratadas como vazias. Commit 1ebd1e0 adiciona validação de envelope, CI 85 aprovado | Validar campos internos, IDs e referências; testar rollback e preservação do slot |
| P1 | usecase/FinanceUseCase.kt: piso de saldo -1 bilhão e aritmética semanal sem proteção uniforme | Conciliar saldo e lançamentos, testar overflow, idempotência e política de dívida |
| P1 | usecase/SimulateWeekUseCase.kt: clubes fictícios Time A/B quando referência ausente; pênaltis usam Random global apesar de placar com seed | Rejeitar referências inválidas, usar RNG consistente |
| P2 | usecase/DatabaseIntegrityUseCase.kt: validação filtra todos os jogadores por clube; reparo gera atletas e converte órfãos em agentes livres | Agrupar por clube, backup e trilha de reparos |
| P2 | .github/workflows/android.yml: testes unitários e APK debug, sem instrumentação; Firebase fictício para compilação quando segredo ausente | Testes em emulador/aparelho, lint e auditoria de dependências |

Riscos a investigar, não bugs confirmados nesta revisão: limpeza de fixtures duplicadas em GameViewModel (identidade por competição/fase/temporada); diferenças de modificadores defensivos entre GameEngine instantâneo e detalhado; repetição de avanço semanal/temporada, contratos e empréstimos; concorrência de slots; limites de editor, scouting, evolução, base, táticas e navegação. Investigar GlobalFootballSystem, SuperMundialSystem, GenerateCalendarUseCase, SeasonTransitionUseCase, ProcessTransfersUseCase, PlayerEvolutionUseCase, YouthAcademyUseCase, ScoutingUseCase e ViewModels/telas. Testes existentes de 20 e 100 temporadas não substituem fluxo real; teste de 100 temporadas usa registros sintéticos e exige saldo positivo, revisar representatividade sem enfraquecer asserções.

## Histórico comprovado do JSON
- d3c42f2: save, teams, players, fixtures, records, transactions, sem versão.
- 8e71708: acrescenta installments e loans, sem versão.
- 550526c: backupVersion 1, databaseVersion 17, appVersion, createdAt e todas as coleções, incluindo legends, offers, orders, historicoEvolucao.
- f9e263a: DTO nullable, exportador continua emitindo todas as coleções.
Não inferir versão Room de JSON sem versão. Um arquivo moderno truncado pode parecer legado: exigir conversão explícita, preservar original, verificar campos históricos e não preencher dados desconhecidos silenciosamente. Investigar entidades históricas e defaults reais antes de converter. Validação atual rejeita legado sem versão deliberadamente. Ainda não cobre todos os campos internos, chaves duplicadas, integridade referencial ou teste de importação real.
