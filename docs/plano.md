# Meraki — Plano de desenvolvimento

Cada etapa é pequena, testável e termina em algo verificável. Do fim da Fase 2 em diante, cada etapa termina também num **APK instalável**.

## Fase 0 — Conceito e design ⏳ em avaliação

- [x] Modelo de domínio e glossário (`dominio.md`)
- [x] Validação de cinco cenários reais (`cenarios.md`)
- [x] Protótipos visuais comparativos (quadro "Meraki — Direções visuais")
- [x] Registro de decisões (`decisoes.md`)
- [ ] **Aprovação:** modelo (D-002, D-003), stack (D-004 a D-008), direção visual (D-009), decisões em aberto D1–D8 de `dominio.md`
- [ ] Refinamento da direção escolhida: telas Hoje, Projeto, Diário e captura, no claro e no escuro; *tokens* finais (cor, tipo, espaçamento, forma)

## Fase 1 — Fundação

O objetivo é um app que abre, com o sistema de design, o banco e o backup prontos e testados.

1. **Esqueleto:** projeto Gradle (catálogo de versões), módulos, `minSdk`, Compose rodando uma tela vazia, ktlint/detekt. Workflow do GitHub Actions gerando o APK de debug.
2. **Sistema de design:** *tokens*, tema claro/escuro, fontes embutidas, componentes básicos (texto, botões, linha de atividade, cartão de prática, marcador de projeto), catálogo visual com testes de captura de tela.
3. **Domínio em Kotlin puro:** entidades, ritmo e constância, dia lógico, critério de progresso, com testes unitários.
4. **Persistência:** esquema Room v1, DAOs, repositórios, esquema exportado, testes de DAO.
5. **Backup e restauração:** exportação e importação ZIP/JSON, prévia, teste de ida e volta.

## Fase 2 — Ciclo principal (início do uso real)

1. Áreas e projetos: criar, editar, cores, estados.
2. Seções e atividades: criar, ordenar, checklist.
3. Hoje (lista): plano do dia, concluir → registro, pendências.
4. Captura rápida ("A organizar").
5. **APK 0.1**: primeira versão para uso diário, com backup.

## Fase 3 — Práticas e Diário

Práticas com ritmo e constância; registro manual; o Diário; o detalhe do projeto com progresso e trama.

## Fase 4 — Tempo

Linha do tempo, prazos próximos, lembretes, dia lógico configurável, revisão de pendências.

## Fase 5 — Refinamento

Estatísticas, movimento, widget, acessibilidade, polimento visual.
