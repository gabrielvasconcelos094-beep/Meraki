# Meraki — instruções para sessões de desenvolvimento

App Android de organização pessoal para projetos de longa duração: um caderno de ofício para intencionar, planejar e registrar.

## Leia antes de trabalhar

- `docs/dominio.md`: modelo de domínio e glossário (fonte da verdade conceitual)
- `docs/decisoes.md`: decisões aprovadas (✅) e propostas (🟡). Não contrarie uma decisão ✅ sem registrar uma nova.
- `docs/plano.md`: fases e etapa atual
- `docs/cenarios.md`: cenários reais que o modelo precisa continuar atendendo

## Regras de trabalho

- Decisões importantes são **propostas ao usuário antes** de serem consolidadas. Nada vira ✅ sem aprovação explícita.
- Etapas pequenas, testáveis e documentadas. Não ampliar o escopo além de `dominio.md`, seção 8.
- Código em inglês; textos da interface em português, sempre em `strings.xml`.
- O usuário escreve em português; responda em português.
- Funcionamento offline; nenhuma permissão de internet no MVP.
- Backup e restauração precisam funcionar antes de qualquer uso real com dados.
- Fora de escopo por decisão: biblioteca científica e observações científicas na interface.
- O repositório é público: nunca commitar dados pessoais, chaves ou credenciais.
