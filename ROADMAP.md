# Plano diretor
1. Segurança de saves (P0): Conversão explícita, validação do JSON, cópia transacional por slot, recuperação em slot vazio e testes de rollback e isolamento implementados. Faltam homologação em aparelho e fontes verificáveis das versões Room 1 a 14. Reinício protegido por checkpoint, isolamento do avanço semanal, recuperação apenas em slot vazio e reconciliação da lista com Room implementados. Aceite envolve preservação verificável dos dados, fixtures históricas e testes do fluxo real. As regressões cobrem a criação de carreira com catálogo editado, a recusa de destinos ocupados, a restauração do catálogo padrão com 76.320 atletas e calendário de estreia e a conversão em fluxo de backups históricos do mesmo volume.
2. Finanças (P1): conciliação saldo/ledger, aritmética segura, receitas, salários, patrocínios, empréstimos, parcelas, repetição de operações e economia multitemporada. Aceite: invariantes contábeis e testes extremos.
3. Integridade esportiva: calendário, identidade de partidas, classificação, desempates, acessos, rebaixamentos, competições nacionais/internacionais e transições idempotentes. Aceite: nenhuma partida indevida ou transição duplicada.
4. Motor de simulação: RNG reproduzível, consistência entre modos, táticas, estatísticas e IA; medir distribuição de gols e vantagem de casa.
5. Carreiras longas: evolução, aposentadoria, base, scouting, contratos e IA de mercado. Ampliar testes existentes de 20/100 temporadas com fluxos reais e invariantes.
6. Desempenho: medir consultas, memória, tempo de simulação, concorrência, estabilidade; otimizar com métricas antes/depois.
7. Experiência: interface, navegação, acessibilidade, estados de erro/carregamento, histórico, notícias e objetivos. Novas regras só com justificativa.
8. Lançamento: lint, dependências, instrumentação, atualização sobre APK anterior, aparelho físico, assinatura, documentação e homologação. Merge somente mediante autorização futura explícita.

Trabalhar uma entrega por vez; comprovar problema, corrigir, testar, verificar CI, registrar. Prioridade atual: fase 1. Não iniciar funcionalidades novas enquanto riscos P0 persistirem.
