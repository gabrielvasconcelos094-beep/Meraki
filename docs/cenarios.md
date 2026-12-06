# Meraki — Validação de cenários reais

> **Estado:** proposta da Fase 0, aguardando aprovação.
> Objetivo: percorrer cinco usos reais contra o modelo de `dominio.md`. Quando um cenário não cabe no modelo, o modelo muda **agora**, antes do código.

Cada cenário traz: a modelagem, uma semana simulada e as **tensões** encontradas, com a resolução proposta. As tensões estão resumidas na seção final.

---

## C1. Estudo de História Antiga

**Situação.** Estudo autodidata, sem prazo, com livro-base, videoaulas, fichamentos e revisões.

**Modelagem.**

- Área **História** (cor: damasco)
  - Projeto **História Antiga**. Intenção: "Uma visão panorâmica, da invenção da escrita à queda de Roma." Critério: **Atividades**.
    - Seções: Mesopotâmia · Egito · Grécia · Roma
    - Atividades (seção Egito): "Ler cap. 4 — Império Antigo", "Aula 6: o Reino Antigo", "Fichamento do cap. 4", "Revisão: Egito, parte 1"
  - Prática **Leitura de História**, 30 min, 4×/semana, vinculada à **área**

**Semana simulada.**

- Segunda: planeja "Ler cap. 4" e "Aula 6" para hoje; faz a prática de leitura (35 min). Conclui "Ler cap. 4" → registro `TASK_DONE`; prática → registro `PRACTICE`.
- Terça: não abre o app. "Aula 6" fica como pendência.
- Quarta: o Hoje mostra "1 atividade de dias anteriores". Escolhe "Trazer para hoje".
- Domingo: abre o projeto e vê 2 de 4 seções, 38 h dedicadas e o diário do projeto.

**Tensões.**

- **T1. Leitura que atravessa seções.** Um mesmo livro cobre Egito e Grécia. *Resolução:* não é problema; as atividades nomeiam capítulos. Materiais com metadados ficam para a v2.
- **T2. Revisão espaçada** ("revisar Egito daqui a 7 e 30 dias"). *Resolução:* fora do MVP. Hoje se resolve criando atividades de revisão com data planejada. Registrado como ideia para depois do MVP.
- **T3. A prática de leitura conta para o projeto?** Ela está vinculada à área, então soma no tempo da **área** História, mas não no projeto História Antiga. *Resolução:* se o usuário quer que conte no projeto, vincula a prática ao projeto. Regra mantida: cada prática tem um único contêiner; o tempo sobe para a área.

✅ O modelo cobre o cenário.

---

## C2. Alemão até o B1

**Situação.** Objetivo com marco claro (exame B1 em junho/2027) e uma prática diária de estudo.

**Modelagem.**

- Área **Alemão** (cor: sálvia)
  - Projeto **B1 até junho/2027**. Critério: **Marco** ("Aprovado no exame B1"). Prazo: 30/06/2027.
    - Seções: A2 consolidado · B1.1 · B1.2 · Preparação para o exame
  - Prática **Alemão**, 40 min, 4×/semana, vinculada ao **projeto**
  - Projeto **Ler *Der Vorleser* em alemão**. Critério: **posição**, 208 páginas. Estado: **Planejado**.

**Semana simulada.**

- A prática aparece todo dia no Hoje com "2 de 4 nesta semana" e desaparece (marcada como cumprida) ao atingir 4.
- Viagem de duas semanas: pausa o projeto B1. A prática some do Hoje; essas semanas não contam na constância.
- Ao voltar: retoma o projeto. A constância continua de onde estava.

**Tensões.**

- **T4. Marco não mostra progresso.** "Aprovado no B1" é sim/não; durante meses o projeto ficaria em "0%". *Resolução:* com critério **Marco**, o projeto exibe o tempo dedicado e a constância das práticas vinculadas, nunca uma porcentagem. Isso confirma a decisão de não usar "% concluído" como métrica universal.
- **T5. Depois do B1, a prática continua.** *Resolução:* ao concluir o projeto, o app oferece **mover a prática** (para a área ou para um novo projeto "B2"). Os registros passados continuam ligados ao B1.
- **T6. Livro para ler "depois".** *Resolução:* estado **Planejado** (ver C3).

✅ O modelo cobre o cenário com as regras de mover prática e de exibição do critério Marco.

---

## C3. Leitura de um livro e lista de leituras

**Situação.** Ler *A Montanha Mágica* (850 p.) e manter uma lista de livros desejados.

**Modelagem.**

- Área **Leituras** (cor: lavanda)
  - Projeto ***A Montanha Mágica***. Critério: **posição**, 850 páginas.
  - Atividades avulsas da área (lista de desejos): "Ler *Os Buddenbrook*", "Ler *Doutor Fausto*"…

**Semana simulada.**

- Depois de ler, registra "Estou na página 312". O progresso mostra 37%, calculado pela posição e não pela soma.
- Registra também 45 min de leitura no mesmo registro (posição + duração).
- Ao terminar o livro: conclui o projeto e vê a retrospectiva: 34 dias, 22 sessões, 19 h.

**Tensões.**

- **T7. Leitura se mede por posição, não por incremento.** Ninguém pensa "li +23 páginas"; pensa "estou na 312". Somar incrementos geraria erros. *Resolução:* critério **alvo numérico, posição**, com registros do tipo `POSITION`. Já incorporado em `dominio.md`.
- **T8. Uma lista de desejos de 30 livros como projetos poluiria a lista.** *Resolução em duas partes:*
  - livros desejados entram como **atividades avulsas da área**;
  - ao começar, **promover a atividade a projeto**.
  - Além disso, o estado **Planejado** serve para quem prefere criar o projeto antes de começar.
  Ambas as resoluções já estão em `dominio.md`.

✅ O modelo cobre o cenário com as mudanças T7 e T8.

---

## C4. Curta-metragem e ciclo de filmes

**Situação.** (a) Produzir um curta: roteiro, pré-produção, filmagem e montagem, com datas importantes. (b) Assistir à filmografia de Kurosawa.

**Modelagem (a).**

- Área **Cinema** (cor: rosa)
  - Projeto **Curta "Maré Baixa"**. Critério: **Atividades**. Prazo: entrega no festival, 15/08/2027.
    - Seções: Roteiro · Pré-produção · Filmagem · Montagem
    - Atividade "Filmagem — diária 1" com data planejada e hora
    - Atividade "Fechar roteiro (versão de filmagem)" com **prazo** 15/03

**Modelagem (b).**

- Projeto **Ciclo Kurosawa**. Critério: **Atividades**; uma atividade por filme ("Rashomon (1950)"…). A nota do registro guarda a impressão sobre cada filme.

**Tensões.**

- **T9. Prazo de etapa** ("Pré-produção fechada até 15/05"). As seções não têm prazo. *Resolução:* uma atividade-marco com prazo dentro da seção ("Pré-produção fechada", prazo 15/05). Não adicionar prazo a seções no MVP; reavaliar com uso real.
- **T10. Escrita: progresso por contagem de palavras.** O roteiro (ou um romance) mede-se por palavras ou páginas escritas. *Resolução:* critério **posição** ("contagem atual: 12.400 palavras"), o mesmo mecanismo de T7.
- **T11. Colaboradores** (equipe do curta). *Resolução:* fora de escopo. O Meraki é pessoal; quem quiser cita nomes no texto da atividade.

✅ O modelo cobre o cenário; colaboração fica conscientemente de fora.

---

## C5. Semestre universitário

**Situação.** Quatro disciplinas, aulas em horários fixos, provas, trabalhos e leituras obrigatórias.

**Modelagem.**

- Área **Universidade** (cor: azul-névoa)
  - Projeto por disciplina: **Filosofia Antiga**, **Historiografia**… Prazo: fim do semestre. Critério: **Atividades**.
    - Seções por unidade do programa
    - "Prova 1" como atividade com **prazo** e data planejada
    - "Leitura: *Fédon*, 57a–84b" com data planejada

**Tensões.**

- **T12. Aulas em horário fixo semanal** (seg e qua, 19h). Não são práticas (são obrigações, não cultivo), nem atividades únicas. **Esta é a maior lacuna encontrada.** Alternativas:

  | Opção | Custo | Avaliação |
  |---|---|---|
  | a) Prática com dias fixos + horário | zero | funciona (aparece na linha do tempo às 19h), mas distorce o conceito: "faltar à aula" vira queda de constância |
  | b) Ler o calendário do sistema (somente leitura) | médio; permissão de calendário | a solução certa para quem já tem as aulas no Google Agenda; v2 |
  | c) Tarefas recorrentes no MVP | médio-alto; segundo comportamento do motor de ritmo | amplia o escopo do MVP |

  *Proposta:* MVP com (a) como solução provisória e documentada, e (b) priorizada logo depois do MVP. Decisão **D8** em `dominio.md`.

- **T13. Fim do semestre: quatro projetos para concluir de uma vez.** *Resolução:* aceitável no MVP (concluir um a um). Ações em lote ficam para depois.
- **T14. Disciplinas do próximo semestre.** *Resolução:* estado **Planejado** de novo, o que reforça sua inclusão.

⚠️ O modelo cobre o cenário com uma limitação assumida (T12).

---

## Resumo: mudanças no modelo originadas pelos cenários

| Tensão | Mudança | Situação |
|---|---|---|
| T7, T10 | Critério de progresso por **posição** (além do acumulado) e registro `POSITION` | incorporado em `dominio.md` |
| T6, T8, T14 | Estado de projeto **Planejado** | incorporado; decisão D3 |
| T8 | **Promover atividade a projeto** | incorporado |
| T5 | **Mover prática** entre contêineres preservando o histórico | incorporado |
| T4 | Critério **Marco** exibe tempo e constância, nunca porcentagem | incorporado |
| T3 | Prática com contêiner único; tempo sobe para a área | confirmado |
| T12 | Compromissos fixos: solução provisória + calendário na v2 | decisão D8 |
| T2, T9, T11, T13 | Revisão espaçada, prazo de seção, colaboração, ações em lote | fora do MVP, registradas |
