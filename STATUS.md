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
Verificar CI do HEAD atual antes de editar. Nenhum teste em aparelho físico confirmado.

## Próxima tarefa
Investigar entidades e exportadores históricos d3c42f2, 8e71708, 550526c e implementar conversão segura explícita com fixtures reais, sem aceitar silenciosamente backups modernos incompletos. Testar preservação do original, rollback e isolamento. Não alterar main, não fazer merge. A descrição do PR precisa atualização. Auditoria completa de segurança, schemas anteriores a 14 e testes de interface continuam pendentes.
