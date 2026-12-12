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

## Auditoria de 08/12/2026 — HEAD 0b2e0b1

Inventário com SHA-256 e verificações de formato para os 174 arquivos versionados. Revisão manual dos fluxos de maior risco, incluindo as oito áreas do plano diretor. O CI 102 aprovou o HEAD e o PR #1 está em rascunho. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48089897192

| Prioridade | Achado | Próxima ação |
|---|---|---|
| P0 | Com 76.320 jogadores, só os 47 campos obrigatórios de cada jogador geram pelo menos 55.713.600 caracteres em JSON. O limite para publicar e recuperar a cópia é de 32 milhões. | Reproduzir com o catálogo completo em banco temporário. Validar cópia, restauração, memória e atomicidade. |
| P0 | A criação de carreira reconstrói o catálogo e limpa as tabelas do slot. A transação não confirma a ausência de uma carreira existente. Os vídeos mostram Cruzeiro em 98 na seleção e 81 após a criação. | Reproduzir com bancos temporários e proteger slot ocupado e edições do catálogo. |
| P0 | A preparação de catálogo usa o repositório do slot ativo em cada acesso, inclusive após suspensões. A checagem de geração só ocorre após o seed. | Simular troca de slot durante uma consulta e garantir que as escritas permaneçam no slot de origem. |
| P0 | O validador de backups aceita capacidade de estádio abaixo de 1.000. A bilheteria usa um intervalo de 1.000 à capacidade do estádio e falha se o limite superior for menor. | Exercitar restauração e rodada em casa. Conferir o comportamento esperado para dados históricos comprovados. |
| P1 | O fechamento semanal confirma finanças antes das demais etapas e antes de salvar a semana seguinte. Uma interrupção pode permitir repetição dos efeitos financeiros. | Injetar falha entre as etapas e testar retomada. |
| P1 | Compras parceladas conferem o limite de elenco e de salários antes da transação. | Testar contratações concorrentes e validar limites sob a mesma transação. |
| P1 | O JAR do Gradle Wrapper versionado falha ao abrir como ZIP, `gradlew` tem modo 100644 e o CI recria o wrapper antes dos testes. Dez WebP de ícones e o PNG de referência falham na decodificação local. | Recuperar binários de fonte comprovada e validar um checkout limpo. |
| P2 | A preparação do catálogo, o reparo de elencos ao abrir o slot e a publicação separada dos dados da carreira são candidatos a explicar a latência observada nos vídeos. | Medir etapas separadamente em aparelho. |

A auditoria de formato cobre o inventário inteiro. A revisão semântica aprofundada, a instrumentação, a auditoria de dependências e a homologação física seguem pendentes. A evidência Room continua insuficiente para os schemas completos de 1 a 14.

## Verificação complementar do calendário real

- P0. A geração original do Mundial em 2026 e 2030 criou 48 partidas por temporada. Em cada temporada, 19 IDs de participantes virtuais foram gerados pelo código do Mundial e não constam dos 2.544 clubes persistidos no catálogo padrão. O validador de backups exige referências a clubes persistidos e recusa esse calendário legítimo. A regressão anterior de 76.320 jogadores exercitou o volume com um catálogo sintético sem partidas.
- Preservar as identidades definidas pelo gerador do Mundial. Distinguir suas referências comprovadas de IDs ausentes arbitrários e cobrir geração do calendário, backup, restauração e simulação com o catálogo padrão.

## Reparos verificados em 09/12/2026

- O backup e a recuperação passaram em Room com 76.320 atletas do catálogo padrão e o calendário de estreia. As 48 partidas de grupos do Mundial mantiveram as referências geradas. A simulação da CPU rejeita referências desconhecidas e os pênaltis são reproduzíveis. CI 107 aprovado. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48280585719
- A conversão dos envelopes históricos comprovados processa o JSON em fluxo e usa um arquivo temporário até a escolha do destino. A regressão converteu 76.320 registros e preservou um saldo acima do limite de precisão inteira de um Double. CI 108 aprovado. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48282797895
- Wrapper oficial 8.10.2 validado por SHA-256. Os vetores do projeto substituíram os WebP inválidos, e o teste visual regenerou o PNG. O checkout limpo compilou o APK e aprovou 82 testes.

## Retorno dos três vídeos de homologação

- No primeiro vídeo, a abertura do elenco do Cruzeiro levou cerca de cinco segundos e a lista exibiu as notas anteriores por cerca de dois segundos após o diálogo fechar. O editor antes disparava a geração de todos os elencos quando o banco não tinha jogadores. A preparação agora gera apenas o elenco solicitado e reaproveita as edições ao criar a carreira. A listagem global completa continua disponível.
- No segundo vídeo, os atletas exibidos na carreira estavam com nota 99. O Elenco Room (Retrô) mostrava carregamento. A revisão encontrou uma consulta global presa ao slot 1 e uma escrita automática de jogadores de exemplo quando o resultado estava vazio. A tela usa o slot ativo e começa pela consulta do clube atual. A visualização global continua disponível e abrir a tela não grava jogadores.
- No terceiro vídeo, o Cruzeiro venceu o Remo por 4 a 1 e o calendário avançou de 10 para 17 de janeiro de 2026. A gravação do placar e das estatísticas da partida ao vivo passou a compartilhar a transação antes de liberar o retorno. As estatísticas consultam os participantes em lote, e a oferta semanal consulta os clubes disponíveis apenas quando for sorteada.
- Repetir a medição em aparelho com um slot de teste fresco e várias semanas consecutivas. Os vídeos não exercitaram cópia e restauração.

## Auditoria de 10/12/2026 — proteção de saves

- O reinício antigo alterava a semana antes de substituir as partidas de todas as temporadas e zerava gols de carreira. O novo limite de segurança permite reconstruir a temporada somente na semana 1, antes de partidas e lançamentos semanais. Ele exige checkpoint validado, fixa o slot e substitui as partidas da temporada dentro da mesma transação que restaura a condição dos jogadores. O reinício de uma temporada em andamento precisa de uma regra de produto e de um estado verificável do início da temporada para evitar reaplicar efeitos.
- O menu consulta o Room quando existe arquivo de banco e usa o progresso confirmado para mostrar a ocupação. Um arquivo que o aplicativo não consegue abrir continua protegido como ocupado. A restauração utiliza exclusivamente o contrato de destino vazio. A validação recusa empréstimos ativos órfãos ou duplicados, preservando as referências históricas de contratos encerrados.
- O observador de carreira associa repositório e metadados ao mesmo slot. A rotina duplicada de reparo no observador foi removida, e a seleção mantém o reparo no repositório da sessão.

## Verificação da correção de calendário

- Avançar a semana consulta a data da sessão de origem e bloqueia o fechamento quando há jogo pendente do clube. O jogo ao vivo e a opção de pular compartilham o resultado, e a folga pode ser processada sem abrir a tela de partida. O painel e a classificação usam consultas por temporada. Jogos distintos da mesma competição na mesma semana permanecem no calendário.
- A transição real para 2030 gera 48 jogos de grupos do Mundial. O teste de 100 temporadas manteve os 38.000 jogos da Série A e validou mais 1.200 partidas de grupos. A homologação dos comandos no aparelho continua pendente.

## Verificação da correção de mercado

- Compra à vista, compra parcelada e empréstimo só confirmam a vaga dentro da transação. A proposta e a contraproposta informam o resultado do banco, e a confirmação final evita executar uma segunda compra. As cláusulas ainda exigem decisão de produto.
- As saídas de staff, scouting e base passaram a conciliar com o extrato. As regressões cobrem a última vaga e o rollback da contratação de scouting quando o lançamento falha.

## Verificação de carreira e categorias de base

- A abertura de uma carreira escrevia as promessas da base com campos delimitados, e a tela só tentava ler JSON. A base agora lê os dois formatos produzidos pelo projeto. A promoção de uma promessa confirma vaga, saldo, retirada da lista, atleta e extrato dentro da mesma transação. A revelação direta cria uma promessa na confirmação, preserva a lista existente e exige o valor anunciado.
- O fechamento semanal verifica a presença do atleta antes de calcular a taxa de empréstimo. Um empréstimo ativo órfão é encerrado sem cobrança e permanece no histórico.

## Verificação de checkpoint e diagnóstico

- “Salvar e sair” aciona um checkpoint antes da navegação. A gravação com falha deixa o usuário na carreira e informa o estado da cópia.
- O diagnóstico usa o relatório de leitura e apresenta inconsistências reais. O reparo manual gera a cópia anterior em uma ação separada e confirmada.

## Homologação de recuperação em Android

- `CareerRecoveryInstrumentedTest` usa Room com WAL e o mesmo código de gravação e recuperação usado pelo aplicativo. Exercita a falha SQL durante a restauração, rollback, restauração em nova tentativa, recusa de destino ocupado e isolamento do avanço semanal.
- Com Android conectado, executar `./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.CareerRecoveryInstrumentedTest`. A homologação em aparelho continua a exigir o teste do seletor de arquivos e do fluxo “Salvar e sair”, interrupção e recuperação pela interface, usando carreiras descartáveis.
