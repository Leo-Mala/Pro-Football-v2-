# Plano diretor
1. Segurança de saves (P0): CI 85 aprovado; investigar conversão explícita dos formatos históricos, validar JSON interno, referências, duplicidades e limites; backup preventivo, restauração atômica, rollback, isolamento de slots, interrupções e migrações reais. Aceite: nenhuma perda silenciosa, fixtures históricos e testes da importação real.
2. Finanças (P1): conciliação saldo/ledger, aritmética segura, receitas, salários, patrocínios, empréstimos, parcelas, repetição de operações e economia multitemporada. Aceite: invariantes contábeis e testes extremos.
3. Integridade esportiva: calendário, identidade de partidas, classificação, desempates, acessos, rebaixamentos, competições nacionais/internacionais e transições idempotentes. Aceite: nenhuma partida indevida ou transição duplicada.
4. Motor de simulação: RNG reproduzível, consistência entre modos, táticas, estatísticas e IA; medir distribuição de gols e vantagem de casa.
5. Carreiras longas: evolução, aposentadoria, base, scouting, contratos e IA de mercado. Ampliar testes existentes de 20/100 temporadas com fluxos reais e invariantes.
6. Desempenho: medir consultas, memória, tempo de simulação, concorrência, estabilidade; otimizar com métricas antes/depois.
7. Experiência: interface, navegação, acessibilidade, estados de erro/carregamento, histórico, notícias e objetivos. Novas regras só com justificativa.
8. Lançamento: lint, dependências, instrumentação, atualização sobre APK anterior, aparelho físico, assinatura, documentação e homologação. Merge somente mediante autorização futura explícita.

Trabalhar uma entrega por vez; comprovar problema, corrigir, testar, verificar CI, registrar. Prioridade atual: fase 1. Não iniciar funcionalidades novas enquanto riscos P0 persistirem.
