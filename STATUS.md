# Estado de transferência — 07/12/2026
Repositório: https://github.com/Leo-Mala/Pro-Football-v2- ; PR https://github.com/Leo-Mala/Pro-Football-v2-/pull/1 ; branch fix/save-migrations-finance. PR aberto em rascunho, sem merge. Base main 5ae21a65cfa39f8498ef12c4ef0e6f0c68e44717. HEAD de código anterior à transferência 1ebd1e070bea32ffd955eb495bf987d73e1ed6d2, 15 commits. Automação não deve ser reativada.

## Histórico de correções (referências abreviadas; conferir git log)
- 917147a / 3c92115: remover fallback destrutivo nos dois builders Room.
- 89dcb45: centralizar upgrade de CT em FinanceUseCase.
- 244ead2: impedir parcelas superiores ao valor da oferta.
- d49415e / ec3821c: proteção de overflow em empréstimo e bônus inválido, testes.
- 7d51c3a: exportação transacional, validação de versões, exclusão de slot transacional.
- d0bb117: teste de migração em memória e preservação de dados; schema reduzido, não valida Room completo.
- d626cb8: round trip Gson e restauração de entidades em teste.
- 4113f1c / 525b929: capacidade de estádio, preço não finito e overflow de premiação; testes de estádio e ingresso.
- 5c470f3 / d80b778 / fb00f21: ampliar round trip, entidades auxiliares e fixtures de múltiplas temporadas.
- 1ebd1e0: BackupJsonValidator, integração na importação e quatro testes de envelope (coleções ausentes/nulas/tipo inválido, versões, JSON truncado e conteúdo extra).

## CI
CI 84 aprovado no fb00f21: https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/47873202048 .
CI 85 do 1ebd1e0 concluído com sucesso, testes unitários e migrações, compilação e upload APK confirmados antes da documentação: https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/47926386786 .
CI 86 do HEAD de partida 7a1e585 aprovado antes da edição, com testes unitários e de migração, APK debug e upload do artefato: https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/47928404336 . Nenhum teste em aparelho físico confirmado.

## Fase 1 — conversão de backups JSON históricos
- A tela de carreiras oferece conversão explícita para uma cópia. Ela abre o original para leitura, valida o conteúdo e usa o seletor de documentos para criar a saída. A conversão independe do banco e dos slots.
- Os formatos sem versão de d3c42f2 e 8e71708 foram conferidos nos exportadores, nos tipos das entidades e em amostras sintéticas serializadas com os DTOs e as entidades daqueles commits. O importador comum ainda exige envelope versionado.
- A saída usa o formato de backup 1 para o banco de destino 17. A data indica a conversão. A versão Room e a versão do aplicativo que geraram o original são desconhecidas. Coleções que o exportador escolhido não gravava ficam vazias na cópia, com aviso antes de salvar.
- O conversor rejeita campos ausentes ou incompatíveis, chaves e IDs repetidos e referências inválidas a clubes. Se um arquivo tiver exatamente os campos de um formato histórico, o JSON por si só não comprova sua origem.
- Há regressões para os dois formatos e um teste do importador real com Room em memória, falha durante o INSERT de empréstimo, rollback e isolamento entre dois repositórios.
- Oito testes de conversão e validação de envelope passaram em execução isolada com JUnit 4.13.2. O APK debug também foi compilado localmente com Gradle 8.10.2 e JDK 17.
- CI 87 aprovado para o commit c096619, com testes unitários, migrações, compilação e upload do APK debug. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/47937643266

## Fase 1 — inicialização, migrações e validação de restauração
- HEAD inicial c275cdf com CI 88 aprovado. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/47938918287
- O rastreamento local mostrou o Robolectric drenando quadros da animação contínua de `pulseGlow` dentro de `ActivityController.visible()`. O smoke test usa vsync simulado de 16 ms e avança três quadros, com asserções de conteúdo visível e atividade em `RESUMED`. A execução isolada passou.
- A versão 15 é a mais antiga encontrada nas declarações Room do histórico Git acessível (0a0b77a, também 13701a5). A versão 16 aparece em 2b01d27, f253caa e 2f5655a. O único schema exportado no Git é 17. As refs remotas contêm apenas `main` e a branch do PR. A API pública retornou zero releases e a busca no histórico não encontrou bancos SQLite ou APKs versionados.
- Os jogadores da versão 15 usavam `@Embedded(prefix = "attr_")`. A migração 15→16 converte essas colunas em JSON, preserva os demais campos, IDs e a sequência de IDs, e rejeita estruturas parciais ou valores incompatíveis. A 16→17 ajusta os índices de jogadores e ordens usando as definições versionadas e mantém as linhas.
- Os testes de migração criam bancos temporários baseados nas entidades comprovadas de 15 e 16 e os reabrem pelo Room para validar o schema de destino. A versão 14 segue coberta apenas pelo teste reduzido existente. Um banco sintético com versão 13 verifica que a ausência de migração preserva o arquivo e seus dados.
- A importação versionada passou a validar registros antes do Gson e da abertura do slot. A conversão histórica usa a mesma validação de campos. Rejeita campos obrigatórios ausentes, tipos incompatíveis, overflow, IDs repetidos, campos desconhecidos e referências inválidas a clubes. Os testes cobrem chaves repetidas no envelope e em objetos aninhados, inclusive com escape Unicode.
- As referências históricas a atletas removidos podem permanecer em registros auxiliares. Os arquivos de origem e os formatos históricos documentados foram preservados.
- Os 19 testes selecionados passaram. A suíte local completa passou com 58 testes, zero falhas e zero testes omitidos, incluindo o smoke test em 3,2 segundos. O APK debug compilou com JDK 17 e Gradle 8.10.2.
- CI 89 aprovado para ac7edc9, com testes unitários e de migração, compilação e upload do APK debug. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/47945469192

## Fase 1 — gestão contínua e variantes do Room 17
- HEAD inicial 497d4ed, CI 90 aprovado e PR #1 em rascunho. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/47946598684
- As diretrizes de gestão contínua e o protocolo de retomada foram registrados em AGENTS.md.
- As entidades da versão 17 mantiveram as colunas, mas mudaram índices de jogadores em 5887109 e de ordens em f9e263a. O Room 18 registra uma migração de índices para as três variantes. O schema 18 foi exportado pelo compilador Room. Comparado ao schema 17 versionado, mantém todas as colunas e acrescenta os três índices de ordens. Os builders dos slots compartilham a mesma configuração. Backups JSON novos declaram o Room 18 e a restauração mantém compatibilidade com os do Room 17.
- Os testes de atualização usam bancos temporários construídos a partir do schema atual e das diferenças de índices comprovadas no Git. A migração preserva a sequência, jogadores, ordens, transações, parcelas e empréstimos. A validação em aparelho e as fontes das versões antigas seguem pendentes.
- Suíte local completa aprovada com 62 testes, zero falhas e zero testes omitidos. APK debug compilado com Gradle 8.10.2 e JDK 17.

- CI 91 aprovado para 22bd07e, com testes, compilação e upload do APK debug. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/47950590980

## Fase 1 — cópia de segurança por slot
- O salvamento manual e automático captura o mesmo formato JSON do exportador. Todas as tabelas são lidas em uma transação Room do slot escolhido. Isso inclui commits já visíveis no WAL.
- A cópia JSON é validada, sincronizada e publicada por renomeação no diretório interno `files/career-backups`. Cada slot tem seu arquivo. Uma falha preserva a cópia anterior e aparece no status de salvamento. As antigas cópias binárias são preservadas.
- A regressão usa um banco temporário em modo WAL, dois slots e uma interrupção de escrita simulada. A próxima validação manual deve usar uma carreira de teste em aparelho.
- Os quatro testes locais selecionados de cópia e restauração passaram, incluindo a captura de dados confirmados no WAL e a preservação da cópia anterior após falha.

- Suíte local completa aprovada com 64 testes e APK debug compilado. CI 92 aprovado para a07f55b, com testes, compilação e upload do APK. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/47952410071

## Fase 1 — recuperação em um slot vazio
- A tela de carreiras permite escolher uma cópia local ou um JSON versionado e restaurá-lo em um slot vazio. O fluxo valida o arquivo antes de abrir o slot e consulta todas as tabelas do destino dentro da transação Room. Um destino com qualquer linha é protegido, inclusive quando os metadados indicam vazio ou a tabela principal está vazia.
- A recuperação usa leitura UTF-8 com limite, mantém o arquivo de origem e registra os metadados do novo slot depois do commit. Os cenários automatizados usam bancos temporários.
- Seis testes selecionados passaram, incluindo recuperação do JSON e da cópia local, proteção de dados auxiliares, rollback após uma falha de gravação e inicialização.

## Fase 1 — recuperação do CI 93
- CI 93 falhou em b965bf7 na preparação do ambiente Robolectric. Sete classes abortaram em `MavenArtifactFetcher` com `IOException` HTTP. O teste de 100 temporadas apareceu como `classMethod FAILED`, antes das asserções. A suíte local do mesmo código concluiu com sucesso e gerou o APK debug. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/47954373186
- O Gradle prepara os SDKs instrumentados 34 e 35 antes dos testes. O Robolectric resolve os SDKs no diretório de build, e os erros de teste mostram a exceção completa. O workflow existente foi mantido.
- O teste de 100 temporadas usa uma sequência fixa de seeds para o motor das partidas, exige que os clubes existam e grava os resultados por rodada. Mantém as asserções existentes e confere 380 resultados persistidos em cada temporada.
- A execução local direcionada aprovou o smoke test e as 100 temporadas, com 38.000 partidas simuladas e 100 registros históricos.
- Suíte local completa aprovada em modo offline com 65 testes, zero falhas e zero omitidos. O teste de estresse confirmou 38.000 partidas e terminou em 217,9 segundos nessa execução. APK debug compilado.
- CI 94 aprovado para b236c70, com suíte completa, compilação e upload do APK debug. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48035571661

## Fase 1 — regressão da recuperação pela interface
- CI 95 aprovado no HEAD de partida bacd443. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48036985575
- O teste Compose percorre a escolha do slot 3, recebe um URI pela integração do seletor, restaura em Room temporário e confere o saldo, o empréstimo e o arquivo original. Reproduziu uma falha do Toast fora da thread principal. A correção despacha o resultado visual na thread principal do Android. A execução direcionada passou.
- O seletor do sistema e os eventos de hardware são simulados no teste. ADB sem aparelho conectado e diretórios de anexos sem novos artefatos históricos.
- CI 96 de fb6701b falhou apenas na espera de ociosidade do Compose antes do corpo da regressão. O teste passou isolado, mas reproduziu a falha na suíte completa. A configuração explícita de aplicação, gráficos nativos e looper pausado resolveu o conflito na suíte local. Os 66 testes passaram, sem falhas ou omissões, e o APK debug compilou. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48039941720
- CI 97 aprovado em a23c045, com testes, compilação e upload do APK debug. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48042066258

## Fase 1 — conversão após recriação da tela
- HEAD inicial e563b97 com CI 98 aprovado. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48043235133
- A conversão pendente fica em um ViewModel enquanto o seletor de destino está aberto. A confirmação tem estado restaurável, e o JSON permanece fora do estado salvo do Android. Se o processo perder o conteúdo pendente, o app solicita nova conversão antes de abrir o destino para escrita.
- Dois testes Compose direcionados passaram. A nova regressão recria a composição enquanto a seleção do destino está pendente, entrega o URI, confere o saldo da saída e verifica os bytes do original. O teste simula o seletor. ADB sem aparelho conectado e diretórios de anexos vazios.
- Suíte local completa com 67 testes, zero falhas e zero omissões. APK debug compilado. CI 99 aprovado em 4e1a219, incluindo upload do APK. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48050190950

## Retorno do teste em aparelho — editor e calendário
- No APK do CI 100, o usuário relatou lentidão no editor e no avanço do calendário. Ao salvar o Cruzeiro em 99, viu atletas em 97 e 98. O CI 100 estava aprovado.
- O editor passa a consultar a contagem de jogadores separadamente e carrega a lista com limite e filtro de equipe/posição. A pesquisa por nome mantém a comparação sem distinção de maiúsculas e roda fora da thread principal. Salvar clube e jogadores usa uma única transação. Salvar uma equipe em 99 aplica força e potencial 99 ao elenco atual, inclusive quando a equipe já tinha 99. A evolução posterior segue as regras existentes.
- O avanço semanal troca a leitura e regravação individual de todo o cadastro por um `UPDATE` de contratos em SQLite. A simulação completa usa consulta de existência de partidas e retirou pausas artificiais de 600, 1.200 e 1.500 ms. A latência em aparelho ainda precisa ser medida no APK atualizado.
- A abertura do editor deixa de disparar a inicialização do cadastro duas vezes e a abertura do diálogo de clube deixa de consultar o elenco completo. As três regressões direcionadas em Room passaram, incluindo a correção de 97/98 para 99 no Cruzeiro, os filtros do editor e as regras de vencimento dos contratos.
- Suíte local completa com 70 testes, sem falhas ou omissões, e APK debug compilado. CI 101 aprovado em 13e1036, com upload do APK. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48088033262

## Próximo ponto de retomada
Fase 1 em aberto. Último commit de código validado 13e1036. ADB executado sem aparelho conectado no ambiente atual. Homologar em aparelho com uma carreira descartável: gerar uma cópia, restaurá-la em outro slot e conferir a recusa de um destino ocupado. Exercitar a seleção de arquivo, a rotação com o seletor de destino da conversão aberto e uma interrupção durante a recuperação. Para os bancos Room 1 a 14, obter APK original ou cópia autorizada do banco para leitura e validar o schema antes de acrescentar migração. Avançar à Fase 2 somente após os critérios de aceite da Fase 1 estarem comprovados.

## Auditoria de 08/12/2026 — Fase 1 em aberto

- Branch `fix/save-migrations-finance` e PR #1 em rascunho confirmados no GitHub. Último commit publicado `0b2e0b1`, CI 102 aprovado. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48089897192
- Inventário de 174 arquivos e achados técnicos atualizados em AUDITORIA.md. A prova local invocou o validador compilado com JSON sintético de 55.789.933 caracteres e confirmou a rejeição pelo limite de 32 milhões. O tamanho é um limite inferior para 76.320 jogadores porque a prova usa valores de um único caractere.
- A criação de carreira reconstrói o catálogo e limpa o destino sem verificar uma carreira existente dentro da transação. O seed de seleção de slot usa um repositório cuja resolução depende do slot ativo. Ambos precisam de regressões com bancos temporários.
- A nova execução local de `testDebugUnitTest` passou com 70 testes, zero falhas e zero omissões. O StartupSmokeTest levou 4,0 segundos e o teste de 100 temporadas levou 296,1 segundos.
- `assembleDebug` concluiu com saídas locais reaproveitadas e o APK passou na verificação ZIP. O lint não concluiu porque `espresso-core:3.6.1` não estava no cache e a tentativa online falhou na resolução DNS. A auditoria detectou um JAR versionado inválido do Gradle Wrapper e 11 imagens com falha de decodificação.
- Retomar pela reprodução da criação de cópia e restauração de uma carreira temporária com o catálogo completo, preservando atomicidade e cópia anterior. Depois, proteger a criação de carreira e o seed contra divergência de metadados e troca de slot. Homologação em aparelho e fontes verificáveis para Room 1 a 14 permanecem pendentes.

## Fase 1 — backups do catálogo completo

- A cópia local grava o JSON versionado num arquivo temporário, valida um registro por vez e só publica a cópia após sincronizar os bytes e validar todo o conteúdo. O leitor moderno usa UTF-8 estrito e limite de 256 milhões de caracteres. A conversão histórica ainda usa o leitor anterior.
- A recuperação lê diretamente do documento ou da cópia local. Mantém a rejeição de duplicatas, a validação antes de abrir o destino e a transação do slot. A leitura mantém as entidades Kotlin necessárias para a restauração, com apenas um registro JSON em memória por vez.
- A regressão prepara 2.544 clubes e 76.320 atletas em banco Room temporário e testa checkpoint e recuperação em outro banco. Os 71 testes da suíte passaram, sem falhas ou omissões, e o APK debug compilou. HEAD remoto de referência `0b2e0b1`, CI 102 aprovado.
- Após validação desta entrega, proteger a criação de carreira em destino ocupado, preservar o catálogo editado e fixar o repositório de origem durante o seed. Depois, testar a restauração com capacidade de estádio incompatível e seguir a ordem de reparos da auditoria.
- Commit publicado `0b7fa78`. CI 103 aprovado no mesmo commit, incluindo compilação e upload do APK e PR #1 confirmado em rascunho. A regressão de catálogo completo concluiu em 36,9 s no Robolectric. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48168012808
- `lintDebug` passou no commit de backups com o proxy HTTPS e o repositório de certificados do ambiente. Nenhuma configuração do repositório foi modificada para executar essa verificação.

## Fase 1 — criação de carreira a partir do catálogo editado

- Implementação validada localmente. A nova carreira verifica progresso real dentro da transação Room, mantém clubes e atletas do catálogo preparado no destino e cria apenas os elencos ausentes. A seleção de país deixa de executar exclusões e a preparação mantém o repositório do slot capturado.
- A regressão usa Room temporário para verificar Cruzeiro e atleta editados em 99, clube personalizado, recusa de inicialização repetida e proteção de lançamentos auxiliares quando a tabela principal está vazia.
- Último commit publicado `803970b`. CI 104 aprovado para esse commit, incluindo compilação e upload do APK, PR #1 em rascunho. Após a aprovação do CI, tratar os limites de estádio e campos financeiros de backups, com regressão da primeira partida em casa após restaurar. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48170730243
- O APK debug da alteração local compilou. O schema Room 18 exportado coincide byte a byte com o versionado. O catálogo padrão tem 2.544 IDs de clubes distintos. A suíte completa passou com 73 testes, zero falhas e zero omissões.
- Verificação complementar durante o CI 104: a geração padrão dos 2.544 clubes e seus 76.320 atletas, seguida de serialização Gson dos jogadores, produziu 104.993.238 caracteres no array, antes das demais tabelas. A medição em JVM confirma a ordem de grandeza em relação ao teto antigo.
- O lint offline passou na entrega dos slots.

## Fase 1 — validação de estádio e registros financeiros

- Implementação validada localmente. A recuperação aceita estádios de capacidade positiva abaixo de 1.000 lugares e preserva o valor restaurado. O cálculo de bilheteria e a estimativa do teto salarial respeitam a lotação real.
- Os validadores verificam capacidade, ingresso, valores, prazos e estados de parcelas e empréstimos antes de abrir o destino. Foram mantidos os casos documentados de taxa semanal zero e ausência de opção de compra.
- Último commit publicado `803970b`, CI 104 aprovado. Após aprovação do CI desta entrega, tornar o fechamento semanal atômico e testar a retomada após falha.
- Na primeira execução local, o limite de memória do ambiente encerrou um daemon depois da compilação do APK. A nova execução completa, com os daemons ociosos encerrados e limite menor no Gradle, passou com 75 testes, zero falhas e zero omissões. A regressão restaurou o estádio de 999 lugares e conferiu a receita da primeira rodada em casa.
- Commit publicado `4ad599f`. CI 105 aprovado no mesmo commit, incluindo compilação e upload do APK e PR #1 em rascunho. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48174264229

## Fechamento semanal e concorrência financeira

- Implementação validada localmente. Finanças, contratos, evolução, torneios e avanço de data compartilham a transação Room. Uma segunda solicitação para a mesma semana já encerrada é descartada. As ofertas calculadas durante o fechamento aparecem apenas após o commit.
- A soma semanal verifica overflow. O piso de dívida existente é mantido e o ajuste fica registrado no extrato para conciliar caixa e lançamentos. Compras e vendas parceladas conferem os limites no destino da transação. Venda em uma prestação registra o recebimento integral sem criar parcela futura.
- As regressões injetam falha na gravação da nova semana, testam retomada, conciliação no piso, overflow, duas compras concorrentes e pagamento único.
- Último commit publicado `4ad599f`, CI 105 aprovado. Próximas ações depois do CI: referências do Mundial, consultas e simulação de calendário, Gradle Wrapper e recursos, backup legado de grande volume e medição em aparelho físico.
- Prioridade P0 descoberta na verificação do calendário real. O Mundial gera 48 partidas e referências a 19 participantes virtuais ausentes da tabela de clubes em 2026 e 2030. A validação atual recusa essas referências. Após aprovação do fechamento semanal, corrigir o reconhecimento dos participantes definidos pelo próprio gerador e repetir o backup com calendário real. O caso de tamanho anterior não continha partidas.
- A suíte completa passou com 80 testes, zero falhas e zero omissões. O APK debug compilou. O piso de dívida, a tentativa repetida da mesma semana e a rejeição de uma segunda compra para a última vaga ficaram cobertos.
- Commit publicado `a3ebabd`. CI 106 aprovado, incluindo compilação e upload do APK e PR #1 em rascunho. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48176711304
- Preparação de build feita fora do checkout. Validei os SHA-256 do Gradle Wrapper e da distribuição Gradle 8.10.2 contra os valores oficiais. O script gerado executou `--version` num projeto temporário. Os ícones que decodificam após reversão ainda têm artefatos visuais. A fonte proposta para a recuperação é a arte vetorial do próprio projeto.

## Fase 1 — backup com calendário real

- Implementação validada localmente. O calendário, o leitor de backups e a simulação compartilham as definições dos participantes virtuais nomeados do Mundial. Referências ausentes continuam inválidas fora das competições e temporadas previstas pelo gerador.
- A rodada da CPU consulta apenas os clubes envolvidos em partidas pendentes. Referência desconhecida interrompe o lote sem gravar placares fictícios. Os pênaltis usam seed da partida. A verificação e o reparo de elencos agrupam jogadores por clube numa única leitura.
- A regressão de 76.320 atletas passou a gerar o catálogo padrão e o calendário de estreia, com 48 partidas de grupos do Mundial. Os 81 testes passaram, sem falhas ou omissões, e o APK debug compilou.
- Último commit publicado `a3ebabd`, CI 106 aprovado. Após a aprovação do CI, corrigir a conversão histórica de grande volume, recuperar o Gradle Wrapper e os recursos e homologar em aparelho.
- Commit do calendário publicado em `6876b4d`. CI 107 aprovado, incluindo compilação e upload do APK. O teste em Room confirmou o ciclo de backup e recuperação do catálogo padrão e do calendário de estreia em 54,2 s. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48280585719

## Fase 1 — conversão histórica de grande volume

- Validada localmente. A conversão usa o leitor em fluxo dos backups e grava uma cópia temporária antes de abrir o seletor de destino. A regressão exercita 76.320 registros em um envelope legado comprovado.
- Último commit publicado `6876b4d`, CI 107 aprovado. Após aprovação do CI da conversão, recuperar o Wrapper e os recursos.
- Suíte completa com 82 testes aprovados, zero falhas e zero omissões. APK debug compilado.
- Commit publicado `ba764b7`. CI 108 aprovado, incluindo compilação e upload do APK. A regressão de conversão em fluxo passou em 11,3 s na JVM. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48282797895

## Wrapper e recursos de build

- O Wrapper oficial do Gradle 8.10.2 e a distribuição foram conferidos por SHA-256. Os ícones corrompidos foram substituídos por recursos XML derivados dos vetores do próprio projeto. O Roborazzi regenerou o PNG de referência, que passou na verificação de integridade.
- Último commit publicado `ba764b7`, CI 108 aprovado. O Wrapper compilou o APK e executou os 82 testes com zero falhas e zero omissões num checkout temporário criado a partir da árvore Git, com configuração de build de teste. Depois da publicação e do CI, retomar pela homologação em aparelho e pelas fontes verificáveis para Room 1 a 14.
- Verificação complementar do APK do checkout limpo: ícones XML presentes nos dois conjuntos de recursos e certificado SHA-256 idêntico ao do APK debug compartilhado antes dos reparos. O ADB não encontrou aparelho conectado.
- Commit `fb07ce6` publicado na branch autorizada. CI 109 aprovado, incluindo testes, compilação e upload do APK. APK local para homologação em `/workspace/shared/downloads/Pro-Football-v2-fb07ce6-debug.apk`, SHA-256 `7d79de811e8c4f57f9c87f4078f22a5a759c2c7fc415a184fb7d97d6b416fdf9`. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48284953886
- O `lintDebug` passou no mesmo checkout limpo. O PR #1 segue em rascunho na branch `fix/save-migrations-finance`.
- Ponto de retomada da Fase 1. Homologar o APK local em aparelho, com uma carreira descartável e um segundo slot livre, para testar cópia, restauração, recusa de destino ocupado, rotação no seletor e avanço de calendário. A comprovação de migrações Room 1 a 14 depende de APKs históricos ou bancos autorizados. Não havia aparelho conectado nem artefatos históricos nos anexos examinados.

## Fase 1 — retorno dos três vídeos em aparelho

- Ponto de partida confirmado no GitHub. Branch `fix/save-migrations-finance`, PR #1 aberto em rascunho, HEAD `fb07ce6`, base `5ae21a6` e CI 109 aprovado. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48284953886
- O editor prepara clubes e elencos separadamente. Abrir o Cruzeiro em um catálogo ainda sem elencos gera só os 30 atletas do clube. A carreira gera os demais elencos e preserva as edições. Salvar em 99 atualiza força e potencial no SQLite em uma transação com o clube. O diálogo mostra a gravação em andamento e fecha após o commit.
- O Elenco Room (Retrô) consulta o slot ativo e começa pelo clube da carreira. A opção de ver todos os atletas permanece. A tela é de leitura e mostra resultado vazio quando o slot não tem jogadores.
- O encerramento natural da partida ao vivo confirma placar e estatísticas na mesma transação antes de liberar o retorno. As estatísticas usam leitura em lote por chave primária. O sorteio de oferta semanal evita carregar todos os clubes quando não há oferta.
- Sete testes direcionados passaram, incluindo os 30 atletas em 99 após criar a carreira, a preservação de um atleta com ID conflitante, a consulta do slot ativo e a preservação de um slot vazio.
- Próxima validação física. Abrir o Cruzeiro no editor de um slot de teste, salvar em 99, conferir o Elenco Retrô e medir o avanço de semanas seguidas. Exercitar separadamente cópia e restauração em slot vazio. O vídeo confirmou uma semana de avanço, mas as medições das mudanças acima ainda dependem do aparelho. A comprovação de Room 1 a 14 continua pendente.
- Validação local final com 84 testes, zero falhas e zero omissões. O teste de 100 temporadas passou em 147,7 segundos. `assembleDebug` e `lintDebug` passaram. O schema Room 18 exportado coincide byte a byte com o versionado.
- APK de teste disponível no arquivo local `/workspace/shared/downloads/Pro-Football-v2-teste-editor-calendario.zip`. SHA-256 do APK `dfec9cc0723e556813dad13a0f0f00c6546d2639c353edd160b86f488d0c7d2c`. A assinatura confere com a do APK local anterior. O ADB não encontrou aparelho conectado.
- Execuções desta branch no GitHub Actions. https://github.com/Leo-Mala/Pro-Football-v2-/actions/workflows/android.yml?query=branch%3Afix%2Fsave-migrations-finance
- Commit `25be0a9` publicado na branch autorizada. PR #1 confirmado em rascunho e a referência remota da `main` segue em `5ae21a6`. CI 110 aprovado no mesmo commit, incluindo testes unitários e de migração, compilação e upload do APK. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48437947667

## Fase 1 — execução da auditoria do HEAD 25be0a9

- Base confirmada no CI 110 e PR #1 em rascunho. Prioridade da auditoria retomada pelo reinício de temporada, restauração em slot vazio e reconciliação de metadados. As alterações foram feitas na branch `fix/save-migrations-finance`.
- Reinício com checkpoint obrigatório, transação Room restrita às partidas da temporada ativa e preservação do saldo, contratos, gols, ofertas e temporadas anteriores. Após a primeira partida ou o fechamento semanal, o reinício é bloqueado para evitar reaplicar a progressão. Uma regra de reinício tardio depende de decisão de produto e de uma origem verificável para restaurar o início da temporada.
- O menu reconcilia o estado da carreira com o arquivo Room. A importação só admite destino vazio. Os metadados são associados à sessão de origem e a validação protege vínculos de empréstimos ativos. Os cenários novos cobrem falha após a retirada das partidas, slot sem metadados e empréstimos órfãos, duplicados e históricos.
- Próxima validação externa: testar cópia e recuperação no aparelho com slots descartáveis e obter fontes autorizadas para Room 1 a 14. Próximos ajustes pendentes da auditoria: comandos de avanço e partida vinculados à sessão, circuito de dinheiro e mercado, transição anual, motor, carreiras longas, perfis de desempenho e instrumentação.
- Validação local do código final com 87 testes, zero falhas e zero omissões. O teste de 100 temporadas concluiu em 129,0 s. `assembleDebug` passou, e o schema Room 18 exportado coincide byte a byte com o versionado. APK de teste em `/workspace/shared/downloads/Pro-Football-v2-teste-saves.zip`, com a assinatura do APK local anterior e SHA-256 do APK `263a85574602d2ac3eeac63dc45101f5f559cac8bb991d212742f3ab22b40ac0`.
- Commit de proteção dos saves `14de11d` publicado. CI 111 aprovado, incluindo testes, compilação e upload do APK. O lint local passou. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48569811855

## Continuação da auditoria — integridade do calendário

- Base `14de11d` com CI 111 aprovado. A folga e o retorno de partida passaram a usar o mesmo comando de avanço, com a temporada, a semana e o repositório da sessão. O fechamento recusa partidas pendentes do clube. Placares da CPU, finanças e avanço confirmam juntos na transação. A conclusão natural e a opção de pular a partida gravam o mesmo resultado e deixam a troca de semana para o retorno à central.
- A consulta de partidas do painel e da classificação é limitada à temporada. Um jogo futuro fica como próximo compromisso e o botão avança o calendário. A limpeza preserva jogos distintos da mesma competição na mesma semana. A interação tática ao vivo e a substituição usam o clube da carreira, inclusive como visitante.
- A virada anual manteve a geração de ligas existente e acrescentou os grupos do Mundial nas temporadas elegíveis. Os novos testes exercitam uma rodada com dois jogos do clube, confirmação idempotente e a transição de 2029 para 2030.
- Suíte local final com 89 testes, zero falhas e zero omissões. O teste de 100 temporadas mantém os 38.000 jogos da Série A e valida adicionalmente 1.200 partidas de grupos do Mundial, resolvendo somente participantes virtuais oficiais. A primeira execução apontou a suposição de clubes exclusivamente persistidos no teste. A segunda aprovou toda a suíte. `assembleDebug` passou.
- APK local de saves e calendário em `/workspace/shared/downloads/Pro-Football-v2-teste-saves-calendario.zip`, validado com a mesma assinatura do APK anterior. SHA-256 do APK `bf7bc443c06b85b7c9a410db99343d7c316f6e4cd30a1cb9c75fc8fb022e556c`.
- Commit `78ac519` publicado na branch autorizada. CI 112 aprovado, incluindo testes, compilação e upload do APK. O lint local passou. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48574031672

## Continuação da auditoria — mercado e extrato

- Base `78ac519` com CI 112 aprovado. A compra à vista e a parcelada usam a mesma transação para validar atleta, clube, elenco, folha e saldo. Empréstimos conferem a vaga no banco dentro da transação, e a compra direta recusa atleta com empréstimo ativo. A negociação usa o resultado da gravação e o preço exibido da compra imediata. O botão de sucesso encerra o diálogo.
- As cláusulas de bônus por gols e solidariedade geram recusa explícita enquanto a regra de pagamento estiver indefinida. Os controles continuam visíveis para que a proposta possa ser ajustada.
- Scouting, staff e melhoria da base gravam o débito e o extrato na mesma transação. A compra de scouting verifica prazo e saldo atuais. A contratação repetida de staff é recusada.
- A próxima tarefa técnica é a continuidade da auditoria de carreira longa, começando pela promoção de promessa da base em transação, eliminação de cobranças de empréstimos ativos sem atleta no banco e ampliação dos invariantes da transição. Continuam pendentes a política de reinício tardio, as cláusulas da negociação, a homologação em aparelho, as fontes de Room 1 a 14, o perfil de desempenho e a validação de release.
- Suíte local final da entrega com 92 testes, zero falhas e zero omissões. Regressões conferiram a disputa entre compra à vista e empréstimo pela última vaga, rollback do scouting quando o extrato falha e conciliação de staff e base. `assembleDebug` e `lintDebug` passaram. APK em `/workspace/shared/downloads/Pro-Football-v2-teste-reparos-auditoria.zip`, com a mesma assinatura do APK local anterior. SHA-256 do APK `0499a812a24d3add77eedfa001d35b2fd6c8f4c585946547cd7274120992cda7`.
- Commit `130dc68` publicado. CI 113 aprovado, incluindo testes, compilação e upload do APK. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48577685561

## Continuação da auditoria — base e empréstimos órfãos

- Base `130dc68` com CI 113 aprovado. A geração de promessas usava texto delimitado e a interface esperava JSON. A leitura aceita os dois formatos comprovados no código. Promoção, descarte e revelação capturam o estado esperado, preservam os demais atletas e registram os débitos anunciados. A promoção de promessa custa R$ 50 mil e a revelação direta custa R$ 250 mil conforme os valores já exibidos antes do reparo. A tela de melhoria da base usa a mesma fórmula do débito.
- O fechamento semanal carrega em lote os atletas de empréstimos ativos. A ausência do atleta encerra o registro sem cobrar taxa e mantém o histórico.
- Os novos cenários exercitam o formato da nova carreira, rollback e concorrência, conservação da lista e do extrato, e a ausência de cobrança em empréstimo órfão.
- Suíte local final com 95 testes, zero falhas e zero omissões. `assembleDebug` e `lintDebug` passaram. APK em `/workspace/shared/downloads/Pro-Football-v2-teste-saves-calendario-mercado-base.zip`, com a assinatura do APK local anterior e SHA-256 `7dd6b247fc337f90cc9cb218853795db596fd194dabad2967b3d3844eb543e3c`.
- Fase 1 permanece aberta. Para a homologação, falta aparelho físico para testar o seletor de arquivos, backup, interrupção, recuperação em slot vazio e preservação de slot ocupado. O ambiente atual não tem aparelho conectado. As migrações Room 1 a 14 precisam de APKs ou bancos históricos autorizados.
- Retomada técnica registrada. Continuar pela verificação do checkpoint em “Salvar e sair”, separar diagnóstico de reparo e medir a abertura do editor e o avanço semanal no aparelho. Depois, prosseguir com paridade do motor, dependências e instrumentação de release. Reinício de temporada em andamento, bônus por gols e solidariedade dependem de regras de produto.
- Commit `941c6ed` publicado. CI 114 aprovado, incluindo testes, compilação e upload do APK. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48580930341

## Continuação da auditoria — checkpoint e diagnóstico

- Base `941c6ed` com CI 114 aprovado. O comando “Salvar e sair” espera a publicação de um checkpoint verificável. Se a cópia falhar, informa o problema e mantém a carreira aberta.
- “Verificar integridade” executa uma leitura consistente e apresenta as ocorrências reais. O reparo exige confirmação e checkpoint prévio. A regressão de diagnóstico confere que a verificação preserva os atletas existentes.
- Corrigida a identificação do pacote no teste instrumentado de inicialização. A execução de instrumentação e a homologação continuam dependentes de aparelho ou emulador. O ambiente atual não tem aparelho conectado e não oferece KVM.
- Suíte local final com 96 testes, zero falhas e zero omissões. A regressão confirmou o diagnóstico sem escrita. `assembleDebug`, `lintDebug` e `assembleDebugAndroidTest` passaram. A instrumentação foi compilada, e a execução segue pendente em Android. O schema Room 18 coincide com o versionado.
- APK local mais recente em `/workspace/shared/downloads/Pro-Football-v2-teste-auditoria.zip`. Assinatura igual à do APK local anterior e SHA-256 do APK `e1f8e297489b80f2284d1bc2cdb23b094147194943e39fabfd921d234c772d28`.
- Retomada da auditoria. Priorizar a homologação da Fase 1 com uma carreira descartável: criar checkpoint com “Salvar e sair”, restaurar em slot vazio, conferir recusa de destino ocupado e validar o avanço semanal. Testar também seletor e interrupções. As fontes históricas para Room 1 a 14 continuam pendentes. Para as etapas seguintes, ficaram registrados paridade do motor, medição e paginação das consultas amplas, validação em Android e dependências. Reinício tardio, bônus por gols e solidariedade exigem regras de produto.
- Commit `9945e12` publicado. CI 115 aprovado, incluindo testes, compilação e upload do APK. https://github.com/Leo-Mala/Pro-Football-v2-/actions/runs/48584200981

## Fase 1 — regressão instrumentada de recuperação

- Base `9945e12`, CI 115 aprovado e PR #1 confirmado em rascunho. A recuperação usa a mesma transação Room no aplicativo, nas regressões locais e no novo teste instrumentado.
- O teste instrumentado usa bancos temporários em WAL e mantém os slots reais fora do ensaio. Confere o checkpoint, injeta uma falha SQLite durante a restauração, verifica o rollback, restaura novamente e avança uma semana apenas na carreira restaurada. Também testa a recusa de destino ocupado e a preservação dos bytes do original.
- O ADB não encontrou aparelho conectado. A execução instrumentada, o seletor real de arquivos, a interrupção do processo e a homologação física seguem pendentes. Os arquivos históricos verificáveis para Room 1 a 14 continuam necessários.
- Validação local com 96 testes, zero falhas e zero omissões. O cenário instrumentado também passou em execução isolada no Robolectric com SDK 34, usando o mesmo corpo de teste. `assembleDebug`, `lintDebug` e `assembleDebugAndroidTest` passaram. Executar o teste instrumentado e documentar a verificação manual do seletor permanece o próximo aceite em aparelho.
- APK local para homologação em `/workspace/shared/downloads/Pro-Football-v2-teste-recuperacao.zip`, com a mesma assinatura do APK local anterior. SHA-256 do APK `0f5548ab91b2b6fea5cba776978a1a0c8ffc616db196ff5b2758ee48813e383e`.
