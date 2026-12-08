# Auditoria técnica — 07/12/2026
Base main 5ae21a65cfa39f8498ef12c4ef0e6f0c68e44717; PR #1. Revisão de árvore e principais módulos, não auditoria exaustiva linha por linha. Caminhos relativos a app/src/main/java/com/example/.

| Gravidade | Evidência / problema | Ação |
|---|---|---|
| P0 | As declarações Room disponíveis começam na versão 15. As variantes da versão 17 têm colunas iguais e três conjuntos declarados de índices de jogadores e ordens (8e71708, 5887109 e f9e263a). | A migração para 18 reconcilia os índices. Validar atualização em aparelho e recuperar fontes das versões 1 a 14. |
| P0 | A antiga cópia do SQLite aberto omitia o WAL e usava um nome diferente para slots secundários. O salvamento passou a gerar JSON validado a partir de uma transação por slot. | O fluxo de recuperação consulta a ocupação real do slot dentro da transação. Homologar interrupções em aparelho. |
| P0 | A restauração em `SaveManagerViewModel` valida envelope, campos, IDs e referências antes de abrir o slot. O rollback foi exercitado em teste. A tela oferece conversão de arquivos históricos. | Homologar a seleção de arquivos e a recuperação em aparelho. As regras de validação e o isolamento têm regressões em Room. |
| P1 | usecase/FinanceUseCase.kt: piso de saldo -1 bilhão e aritmética semanal sem proteção uniforme | Conciliar saldo e lançamentos, testar overflow, idempotência e política de dívida |
| P1 | usecase/SimulateWeekUseCase.kt: clubes fictícios Time A/B quando referência ausente; pênaltis usam Random global apesar de placar com seed | Rejeitar referências inválidas, usar RNG consistente |
| P2 | usecase/DatabaseIntegrityUseCase.kt: validação filtra todos os jogadores por clube; reparo gera atletas e converte órfãos em agentes livres | Agrupar por clube, backup e trilha de reparos |
| P2 | .github/workflows/android.yml: testes unitários e APK debug, sem instrumentação; Firebase fictício para compilação quando segredo ausente | Testes em emulador/aparelho, lint e auditoria de dependências |
| P1 | O CI 93 abortou sete classes antes da execução por falha HTTP na resolução dos SDKs do Robolectric. O teste de 100 temporadas foi afetado na inicialização. | Os SDKs são preparados pelo Gradle e usados localmente pelo Robolectric. O CI 94 aprovou a suíte completa e o APK debug. |

Riscos a investigar, não bugs confirmados nesta revisão: limpeza de fixtures duplicadas em GameViewModel (identidade por competição/fase/temporada); diferenças de modificadores defensivos entre GameEngine instantâneo e detalhado; repetição de avanço semanal/temporada, contratos e empréstimos; concorrência de slots; limites de editor, scouting, evolução, base, táticas e navegação. Investigar GlobalFootballSystem, SuperMundialSystem, GenerateCalendarUseCase, SeasonTransitionUseCase, ProcessTransfersUseCase, PlayerEvolutionUseCase, YouthAcademyUseCase, ScoutingUseCase e ViewModels/telas. Testes existentes de 20 e 100 temporadas não substituem fluxo real; teste de 100 temporadas usa registros sintéticos e exige saldo positivo, revisar representatividade sem enfraquecer asserções.

## Histórico comprovado do JSON
- d3c42f2: save, teams, players, fixtures, records, transactions, sem versão.
- 8e71708: acrescenta installments e loans, sem versão.
- 550526c: backupVersion 1, databaseVersion 17, appVersion, createdAt e todas as coleções, incluindo legends, offers, orders, historicoEvolucao.
- f9e263a: DTO nullable, exportador continua emitindo todas as coleções.
Não inferir versão Room de JSON sem versão. Um arquivo moderno truncado pode parecer legado: exigir conversão explícita, preservar original, verificar campos históricos e não preencher dados desconhecidos silenciosamente. Investigar entidades históricas e defaults reais antes de converter. O fluxo de conversão explícita aceita os dois envelopes históricos comprovados. A restauração versionada valida chaves duplicadas, campos internos, IDs e referências a clubes. Há regressão com falha durante a importação e verificação do rollback em Room.
