# Meraki — Modelo de domínio

> **Estado:** aprovado (06/12/2026).
> Os itens que estavam marcados como **[decidir]** foram aprovados com as propostas da seção 9.
> Este documento é a referência conceitual do código: quando o código e este texto divergirem, um dos dois está errado.

## 1. Tese do produto (resumo)

O Meraki é um **caderno de ofício** para projetos pessoais de longa duração. Ele sustenta três verbos:

1. **Intencionar**: áreas, projetos e práticas (o que quero construir).
2. **Planejar**: o dia e a semana (quando vou me dedicar).
3. **Registrar**: o diário (o que de fato aconteceu).

Princípios que orientam as regras abaixo:

- **Plano ≠ registro.** O que pretendo fazer e o que aconteceu são dados diferentes. O histórico, o progresso e as estatísticas derivam só dos registros.
- **Pausar não é falhar.** Nada acumula culpa: não há vermelho de atraso, nem sequências que zeram, nem transferências automáticas de pendências.
- **Revelação progressiva.** Tudo além do nome é opcional. Um projeto simples nunca enxerga a complexidade de um projeto complexo.
- **Offline e privado.** Os dados ficam no aparelho; o backup é responsabilidade do app desde o primeiro uso real.

## 2. Visão geral

```
Área (opcional, contínua)
 ├── Projeto (tem intenção; pode terminar)
 │     ├── Seção (opcional, ordenada)
 │     │     └── Atividade ── checklist (1 nível)
 │     ├── Atividade (sem seção)
 │     └── Prática (vinculada ao projeto)
 ├── Prática (vinculada à área)
 └── Atividade avulsa da área

Atividade sem área nem projeto → "A organizar"

Registro (transversal): referencia área, projeto, atividade e/ou prática
```

## 3. Entidades

Campos comuns a todas as entidades persistidas (necessários para backup, lixeira e uma eventual sincronização futura):

| Campo | Tipo | Observação |
|---|---|---|
| `id` | UUID | Nunca inteiro autoincremental |
| `createdAt` | instante (UTC) | |
| `updatedAt` | instante (UTC) | Atualizado em toda modificação |
| `deletedAt` | instante? | Exclusão lógica; a lixeira esvazia após 30 dias **[decidir]** |

### 3.1 Área — `Area`

Domínio contínuo de interesse: História, Alemão, Cinema, Escrita. Nunca "termina".

| Campo | Tipo | Observação |
|---|---|---|
| `name` | texto | obrigatório |
| `color` | chave da paleta | obrigatório; padrão sugerido pelo app |
| `description` | texto? | |
| `sortOrder` | número | ordem manual na lista |
| `archivedAt` | instante? | arquivar esconde, não apaga |

### 3.2 Projeto — `Project`

Um empreendimento com intenção. Pode ser aberto (sem fim previsto) ou finito.

| Campo | Tipo | Observação |
|---|---|---|
| `areaId` | UUID? | projeto pode existir sem área |
| `name` | texto | obrigatório |
| `intention` | texto? | "por que estou fazendo isto"; uma ou duas frases |
| `color` | chave da paleta? | nulo = herda a cor da área |
| `status` | enum | ver 3.2.1 |
| `startedOn` | data? | preenchida ao ativar pela primeira vez |
| `deadline` | data? | prazo do projeto |
| `progress` | critério | ver 3.2.2 |
| `sortOrder` | número | |

#### 3.2.1 Estados do projeto

| Estado | Significado | Efeito |
|---|---|---|
| **Planejado** | Intenção registrada, ainda não iniciado | Não aparece no Hoje; atividades podem ser preparadas |
| **Ativo** | Em andamento | Comportamento normal |
| **Em pausa** | Suspenso, sem culpa | Some do Hoje, dos lembretes e das expectativas de prática; datas planejadas são preservadas |
| **Concluído** | Intenção cumprida (ou encerrada) | Gera retrospectiva; fica consultável |
| **Arquivado** | Fora de vista | Só aparece na busca e no arquivo |

Toda mudança de estado gera um registro de evento no diário (ex.: "Projeto retomado").

O estado **Planejado** não estava na análise original: surgiu da validação dos cenários (ver `cenarios.md`, C3).

#### 3.2.2 Critério de progresso

Uma "meta" não é um nível da hierarquia: é **o que define o progresso de um projeto**. Um projeto tem no máximo um critério:

| Critério | Exemplo | Cálculo |
|---|---|---|
| **Nenhum** | "Leituras de Filosofia" | Mostra tempo dedicado e constância, sem porcentagem |
| **Atividades** | "História Antiga" | atividades concluídas ÷ atividades totais (ignora excluídas) |
| **Alvo numérico, acumulado** | "200 horas de alemão", "52 filmes" | soma das quantidades dos registros do projeto na unidade do alvo |
| **Alvo numérico, posição** | "Ler *A Montanha Mágica* (850 p.)", "Romance: 80.000 palavras" | último valor de posição registrado |
| **Marco** | "Passar no exame B1" | sim/não, marcado manualmente |

Alvos de tempo são declarados em horas e somados a partir das durações em minutos.

### 3.3 Seção — `Section`

Agrupamento ordenado dentro de um projeto ("etapas"). Puramente organizacional.

| Campo | Tipo | Observação |
|---|---|---|
| `projectId` | UUID | |
| `name` | texto | |
| `sortOrder` | número | |
| `completedAt` | instante? | conclusão **manual**; o app sugere concluir quando todas as atividades estão feitas |

### 3.4 Atividade — `Task`

Algo a fazer uma vez. No código, `Task` (evita conflito com `android.app.Activity`).

| Campo | Tipo | Observação |
|---|---|---|
| `projectId` | UUID? | |
| `sectionId` | UUID? | exige `projectId` |
| `areaId` | UUID? | só para atividades avulsas de área (sem projeto) |
| `title` | texto | |
| `notes` | texto? | texto simples |
| `plannedDate` | data local? | **quando pretendo fazer** |
| `plannedTime` | hora local? | só com `plannedDate` |
| `durationMinutes` | inteiro? | estimativa; usado na linha do tempo |
| `dayOrder` | número | ordem dentro do dia planejado |
| `listOrder` | número | ordem dentro do projeto/seção |
| `deadline` | data local? | **até quando precisa estar feito** |
| `completedAt` | instante? | |

`ChecklistItem` (filho de atividade): `taskId`, `text`, `done`, `sortOrder`. Um único nível.

**Data planejada ≠ prazo.** Uma atividade pode ter qualquer combinação das duas.

### 3.5 Prática — `Practice`

Compromisso com um ritmo. Nunca "termina"; pode ser pausada ou encerrada.

| Campo | Tipo | Observação |
|---|---|---|
| `areaId` / `projectId` | UUID? | vinculada a **exatamente um** contêiner, ou a nenhum |
| `name` | texto | "Alemão", "Leitura de História" |
| `measure` | enum | `CHECK` (sim/não), `DURATION` (minutos), `QUANTITY` (com unidade) |
| `unit` | texto? | para `QUANTITY` ("páginas", "exercícios") |
| `sessionTarget` | número? | ex.: 40 (minutos) por sessão; orientativo |
| `rhythm` | regra | ver 3.5.1 |
| `preferredTime` | hora local? | posiciona na linha do tempo; base para lembrete |
| `status` | enum | Ativa / Em pausa / Encerrada |

Uma prática pode ser **movida** de contêiner (ex.: do projeto "B1" para o projeto "B2" ao concluir o primeiro). Os registros passados mantêm o vínculo original.

#### 3.5.1 Ritmo

| Tipo | Exemplo | Aparece no Hoje |
|---|---|---|
| **N vezes por semana** (padrão) | 4×/semana | todos os dias, com contador "2 de 4 nesta semana", até a cota ser atingida |
| **Dias fixos** | seg, qua, sex | só nesses dias |
| **Diária** | todo dia | todo dia |

A semana começa na segunda-feira (configurável). A recorrência **é uma regra, não um conjunto de instâncias**: nunca se criam antecipadamente as ocorrências futuras.

#### 3.5.2 Constância

A métrica principal de uma prática. Não zera quando há uma falha.

- Para cada semana completa: `r = min(1, sessões feitas ÷ sessões esperadas)`.
- Constância = média móvel exponencial de `r` com meia-vida de 4 semanas.
- Semanas em pausa são ignoradas (nem sobem nem descem).
- Apresentação qualitativa, sem número cru: um indicador gráfico acompanhado de uma palavra (ex.: "firme", "regular", "retomando") **[decidir]**.

### 3.6 Registro — `Entry`

**A fonte única do "que aconteceu".** O diário, o progresso, as estatísticas e as retrospectivas derivam daqui.

| Campo | Tipo | Observação |
|---|---|---|
| `kind` | enum | ver abaixo |
| `occurredAt` | instante | |
| `zoneId` | fuso | fuso de origem, para exibir a hora local de quando aconteceu |
| `logicalDate` | data local | o "dia lógico" (ver 4.4), calculado e gravado no momento |
| `durationMinutes` | inteiro? | |
| `quantity` | decimal? | com `unit` |
| `unit` | texto? | |
| `text` | texto | rótulo legível: para atividade concluída, **cópia** do título no momento |
| `note` | texto? | reflexão opcional |
| `areaId`, `projectId`, `taskId`, `practiceId` | UUID? | `areaId` é sempre preenchido quando derivável (para somar na área) |

Tipos de registro:

| `kind` | Origem |
|---|---|
| `TASK_DONE` | concluir uma atividade (desfazer a conclusão apaga o registro, se não foi editado) |
| `PRACTICE` | fazer uma prática |
| `FREE` | registro manual livre ("li 40 páginas de Heródoto") |
| `POSITION` | marcação de posição para critério "posição" ("estou na página 312") |
| `PROJECT_EVENT` | mudança de estado de projeto (iniciado, pausado, retomado, concluído) |

O texto do registro é uma **cópia** (*snapshot*): renomear ou excluir a atividade depois não reescreve o diário. O diário é história.

### 3.6b Falta — `Miss` (v0.3, D-016)

Algo previsto que não foi feito num dia: uma sessão de prática ou uma atividade. Vai para a **reposição**. Tem o dia da falta, o dia escolhido para repor (ou o próximo dia de reposição dos Ajustes) e termina reposta (`resolvedOn`, com um registro marcado "reposição de…") ou descartada. Cada oportunidade de reposição que passa conta como uma *reposição perdida* (até 3), e isso pesa na saúde da planta da área.

**v0.6 (D-031 a D-033):** a reposição vale só dentro da semana da falta: vai sozinha para o próximo dia de reposição da semana (ou o último dia), com dia e horário ajustáveis até o fim da semana. No fim da semana, o que não foi reposto se encerra como *não reposto* (`expiredOn`) e não passa adiante; não há descarte. Práticas "N× por semana" não geram reposição. A saúde da planta passa a vir das semanas (D-034).

### 3.6c Estados de um registro do dia (v0.4, D-017)

Cada prática num dia, e cada atividade no seu dia, tem um de quatro estados: **vazio** (ainda nada), **feito** (`Entry`), **não feito** (`Miss`, com o que impediu e marcadores `Tag`) e **neutro** (`Skip`: "hoje não", sem falha). Ao virar o dia, o que era devido e ficou vazio vira não feito automaticamente (D-018), sem nunca trocar um registro manual.

### 3.6d Meta — `Goal` (v0.4, D-021)

O que um projeto quer alcançar, diferente da **frequência** (ritmo de uma prática). *Desenvolver* (qualitativa), *Entregar* (concreta) ou *Medir* (quantitativa, com alvo, unidade e andamento).

**v0.5 (D-025):** várias metas por projeto, cada uma com período — semana, mês ou datas escolhidas — e status: em andamento, atrasada, não alcançada ou alcançada. As passadas ficam como histórico. Alcançar uma meta não conclui o projeto.

### 3.6e Indicadores da semana (v0.5, D-023)

Cada compromisso tem alvo, feito, perdido e em aberto; o em aberto nunca é cobrado. O plano é a média dos compromissos com peso igual. Sem compromisso, sem número. A planta da área fica **com sede** quando algo da semana já se perdeu (D-024).

**v0.6 (D-028/D-029):** o percentual é feito ÷ devido até a data de corte (hoje inteiro), somando ocorrências; o futuro fica de fora. Práticas "N× por semana" aceitam várias sessões por dia e só passam a ser devidas no último dia da semana. Semana, área e projeto usam a mesma soma. O primeiro dia da semana é configurável (D-030).

### 3.7 Fora do MVP, mas previsto no modelo

- `Note` (caderno do projeto/área), v1.
- Materiais (livros, filmes, cursos) com metadados, v2. Até lá, modelados como projeto com critério "posição" ou atividades.
- Tarefas recorrentes (obrigações), v2, reaproveitando o motor de ritmo das práticas.

## 4. Regras de tempo

### 4.1 Tipos de tempo

| Conceito | Representação | Razão |
|---|---|---|
| Data planejada, prazo | data local (sem fuso) | "um dia", não um instante |
| Hora planejada | hora local | "19h onde eu estiver" |
| Ocorrência de registro | instante UTC + fuso de origem | algo que aconteceu em um momento real |

### 4.2 Pendências (sem transferência automática)

Uma atividade com `plannedDate` anterior ao dia lógico atual e não concluída é uma **pendência**. Ela não muda de data sozinha, nem fica vermelha. O Hoje mostra uma faixa discreta ("2 atividades de dias anteriores") que leva a uma revisão com três ações por atividade:

1. **Trazer para hoje**
2. **Devolver ao projeto** (remove a data planejada)
3. **Reagendar**

### 4.3 Prazos

Atividades e projetos com prazo nos próximos **3 dias** **[decidir]** aparecem numa seção discreta do Hoje. Um prazo vencido é mostrado como informação ("venceu há 2 dias"), sem cor de alarme.

### 4.4 Dia lógico

O dia "vira" na **hora de início do dia**, configurável em Ajustes (meia-noite, 2 h, 4 h ou 6 h; padrão **meia-noite** desde a v0.4, D-019). Um registro feito às 1h30 de terça conta para segunda. O `logicalDate` é calculado no momento do registro e gravado, para que mudar a configuração depois não reembaralhe o histórico.

## 5. O dia: um modelo, duas vistas

As três modalidades da proposta inicial (horários, sequência, livre) **não são modos de dados**. São propriedades opcionais de cada atividade no dia:

- toda atividade planejada para o dia tem uma **ordem** (`dayOrder`), sempre;
- pode ter, opcionalmente, **hora** e **duração**.

Duas vistas sobre os mesmos dados (alternar é instantâneo e não perde informação):

| Vista | Apresentação |
|---|---|
| **Lista** | ordem manual (arrastar); atividades com hora mostram a hora. Modo **Foco** opcional: só a atividade atual em destaque e a próxima |
| **Linha do tempo** | atividades com hora na grade de horas; as sem hora ficam numa bandeja "a qualquer hora" |

Regra de ordenação: ao receber uma hora, a atividade é reposicionada entre as outras atividades com hora, em ordem cronológica; as sem hora mantêm suas posições relativas.

O que o Hoje mostra, em ordem:

1. Faixa de pendências (se houver)
2. Plano do dia: atividades com `plannedDate` = hoje, de projetos **ativos** (e avulsas)
3. Práticas esperadas hoje (de contêineres ativos)
4. Prazos próximos (se houver)

## 6. Efeitos entre entidades

| Ação | Efeito |
|---|---|
| Concluir atividade | cria `TASK_DONE` com `areaId`/`projectId` derivados |
| Desfazer conclusão | apaga o `TASK_DONE` correspondente, se não foi editado; se foi, pergunta |
| Fazer prática | cria `PRACTICE` (duração/quantidade sugeridas pelo alvo de sessão, editáveis) |
| Pausar projeto | suas práticas deixam de ser esperadas; suas atividades somem do Hoje; nada é apagado |
| Retomar projeto | atividades com data passada entram na revisão de pendências |
| Concluir projeto | gera `PROJECT_EVENT`; oferece encerrar ou mover as práticas vinculadas; atividades abertas permanecem como estão |
| Excluir projeto | exclusão lógica em cascata (seções, atividades); **registros permanecem** no diário, sem vínculo ativo |
| Mover prática | registros passados mantêm o vínculo antigo |
| Promover atividade a projeto | cria projeto com o título da atividade na mesma área; a atividade vira a primeira atividade do novo projeto |

**Soma na área:** o tempo e os registros de uma área incluem os de todos os seus projetos e práticas.

## 7. Glossário

| Termo na interface | Nome no código | Definição curta |
|---|---|---|
| Área | `Area` | domínio contínuo de interesse |
| Projeto | `Project` | empreendimento com intenção; pode terminar |
| Intenção | `intention` | por que o projeto existe |
| Seção | `Section` | etapa/agrupamento ordenado de um projeto |
| Atividade | `Task` | algo a fazer uma vez |
| Checklist | `ChecklistItem` | subpassos simples de uma atividade |
| A organizar | `inbox` (consulta, não entidade) | atividades sem área nem projeto |
| Prática | `Practice` | compromisso recorrente com um ritmo |
| Ritmo | `Rhythm` | regra de frequência de uma prática |
| Constância | `consistency` | regularidade de uma prática ao longo do tempo |
| Registro | `Entry` | algo que aconteceu |
| Diário | `Journal` (tela) | linha cronológica dos registros |
| Data planejada | `plannedDate` | quando pretendo fazer |
| Prazo | `deadline` | até quando precisa estar feito |
| Pendência | (derivado) | atividade planejada para um dia que passou, não concluída |
| Dia lógico | `logicalDate` | o dia a que um momento pertence, conforme a hora de início do dia |
| Meta | `Goal` | o que um projeto quer alcançar (qualitativa, concreta ou quantitativa) |
| Frequência | `Rhythm` | quantas vezes ou em que dias uma prática acontece (não é meta) |
| Não feito | `Miss` | algo devido que não aconteceu; vai para a reposição |
| Hoje não (neutro) | `Skip` | dia dispensado sem falha |
| Marcador | `Tag` | obstáculo reutilizável ("Visita", "Cansaço") num não feito |
| Encerramento do dia | `DayClose` | regra que transforma o devido e não registrado em não feito |
| Pousio | `Respite` | uma semana (uma vez por mês) ou duas seguidas (uma vez por ano) em que tudo é opcional (D-055 🟡) |
| Ritmo leve | `RespiteMode.Minimum` | no pousio, quantas vezes por semana a pessoa gostaria de manter uma prática; nunca cobrado |
| Mínimo da semana | `CareLimitChange` | percentual da semana da área abaixo do qual a planta adoece: 50 a 100, padrão 80 (D-057 🟡) |
| Limites das recompensas | `RewardLimits` | percentuais da chuva de flores, do beija-flor e do fantasma (D-056 🟡) |
| Tolerância do jardim | `ToleranceChange` | semanas sem cuidado até a planta morrer: 3, 4 ou 5 (D-054 🟡) |

Convenção: **código em inglês, interface em português** (textos em `strings.xml`, prontos para tradução).

## 8. Escopo do MVP

**Entra:**

- Áreas, projetos (estados e critérios de progresso), seções, atividades com checklist
- Hoje: lista e linha do tempo, pendências, prazos próximos
- Práticas: ritmo, medida, constância
- Registro automático e manual; Diário
- Backup e restauração por arquivo; Auto Backup do Android
- Temas claro e escuro; paleta curada de cores de projeto
- Lembretes simples (por atividade com hora e por prática)

**Fica para depois:** Semana/Agenda, caderno de notas, cronômetro de sessão, captura com linguagem natural, widget, backup automático periódico, estatísticas detalhadas, leitura do calendário do sistema, materiais, modelos de projeto, retrospectiva anual, tarefas recorrentes.

**Adiado por decisão:** biblioteca científica e observações científicas na interface (a investigar depois do MVP, com experiência real de uso).

**Não fazer:** gamificação, social, editor de blocos, seletor livre de cores, subtarefas aninhadas, sincronização em servidor próprio, IA generativa embutida.

## 9. Decisões (aprovadas em 06/12/2026)

| # | Questão | Proposta |
|---|---|---|
| D1 | Nome na interface para `Task`: "atividade" ou "tarefa"? | **Atividade** (menos burocrático, mais próximo de estudo e ofício) |
| D2 | Nome para atividades sem lugar | **A organizar** |
| D3 | Incluir o estado "Planejado"? | **Sim** (ver cenários C3 e C5) |
| D4 | Hora de início do dia lógico | **4h** |
| D5 | Janela de "prazos próximos" | **3 dias** |
| D6 | Apresentação da constância | indicador gráfico + palavra, sem número |
| D7 | Retenção da lixeira | **30 dias** |
| D8 | Compromissos fixos semanais (aulas) no MVP | prática com dias fixos e horário como solução provisória; leitura do calendário do sistema na v2 (ver C5) |
