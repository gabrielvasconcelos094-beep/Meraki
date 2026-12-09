# Análise 0.6: percentuais com data de corte, semana configurável e reposições que fecham com a semana

Data: 09/12/2026. Situação: **análise e proposta, nada implementado.** As decisões marcadas 🟡 esperam aprovação.

## 1. Como funciona hoje

### 1.1 Ocorrências
- Uma recorrência é uma **regra**, não uma lista de ocorrências gravadas (`dominio.md`, 3.5.1). Os horários e dias vêm de `Rhythm`.
- Só ficam gravados os fatos:
  - sessão feita (`Entry`);
  - "não fiz" (`Miss`);
  - dia neutro (`Skip`);
  - conclusão de atividade (`Task.doneDay`).
- O "previsto" é sempre calculado na hora. Por isso, mudar a regra de cálculo não exige migrar ocorrências.

### 1.2 Indicadores (`core/model/Progress.kt`, desde 0.5, D-023 🟡)
- Cada compromisso da semana tem um alvo, que é a **semana inteira**, dividido em três partes:
  - **feito**;
  - **perdido**: o dia passou, ou a frequência já não cabe nos dias que restam;
  - **em aberto**: ainda pode ser feito.
- O número grande da aba Semana é o **feito em relação à semana inteira**. Na terça, as atividades de quarta a domingo já estão no denominador. O usuário tem razão: o número parece baixo sem que nada tenha dado errado. O "em aberto" não é cobrado como perdido, mas pesa no denominador.
- Agregação: **média por compromisso**. Uma prática diária e uma atividade avulsa pesam igual.
- Onde o percentual aparece hoje:
  - semana: aba Semana;
  - área: cartão da planta no Jardim e revisão da semana;
  - histórico: últimas 6 semanas.
- **Projetos não têm percentual semanal.** O cartão do projeto mostra "x de y atividades", que é o critério de progresso do projeto inteiro (`dominio.md`, 3.2.2), e o andamento das metas. Esse é outro conceito e deve continuar com outro nome.
- **Achado importante:** a D-016 ✅ (aprovada) dizia "execução = feito ÷ previsto **até hoje**". A versão 0.5 trocou isso pela semana inteira numa decisão 🟡 ainda não aprovada, o que contrariou uma decisão ✅. O pedido de agora volta ao espírito da D-016, com uma diferença: o dia de hoje entra inteiro no cálculo. Na D-016, hoje só contava depois de feito.

### 1.3 Reposições (`Week.kt`: `MakeUp`, `DayClose`)
- **Como nasce uma falta:** um `Miss` é criado quando o usuário marca "não fiz", ou automaticamente no encerramento do dia (`DayClose`), quando um dia previsto passou sem registro.
- **O encaminhamento automático já existe, mas é invisível:**
  - sem dia escolhido, o prazo é o **próximo dia de reposição** (`MakeUp.nextDay`);
  - a falta aparece em Hoje nesse dia;
  - o dia de reposição não é gravado (é calculado) e a reposição não tem horário;
  - o usuário pode remarcar para **qualquer** data, sem limite de semana.
- **Repor** cria uma sessão com `makeUpFor`, que conta **no dia original** (`Entry.countsOn`). A ocorrência original passa a contar como feita. Isso está correto e deve ficar.
- **Prática "N× por semana":** a falta só nasce no **último dia da semana**, com o que faltou para a meta. Ela nunca tem chance real de reposição dentro da mesma semana.
- **As reposições acumulam entre semanas:** uma falta aberta soma "reposições perdidas" a cada dia de reposição que passa (até 3), semana após semana, e continua aparecendo em Hoje e na Semana.
  - O Jardim usa exatamente isso: a saúde da área é a média dessas marcas. Média ≥ 0,5 deixa a planta doente, ≥ 1,5 muito doente e ≥ 2,5 morta.
  - É assim que uma planta morre hoje.
- **"Descartar" (D-016 ✅):** apaga as consequências de uma falta, com confirmação.
- **Outros jeitos de anular uma falta:**
  - remarcar um dia passado como neutro (a falta é apagada);
  - pausar a prática ou o projeto (deixa de cobrar);
  - excluir a prática (leva as faltas abertas).

### 1.4 Semana e virada do dia
- A semana começa **sempre na segunda-feira**. Isso está fixo em:
  - `Constancy.weekStart` (`with(MONDAY)`);
  - `TodayScreen` (faixa da semana);
  - o "domingo" do `DayClose`;
  - as metas semanais (`Goal.range`).
- O `dominio.md` já dizia "configurável", mas não está implementado.
- A **virada do dia** (meia-noite a 6 h) define o dia lógico. Como tudo trabalha com datas lógicas, a semana termina quando começa o dia lógico seguinte ao último dia da semana. Isso continua valendo com o início da semana configurável.
- O encerramento roda ao abrir o app, ao voltar a ele, na virada do dia e no alarme do widget. Ele é idempotente (`closedThrough`): se o app ficar dias fechado, os dias são encerrados em ordem na próxima abertura, com o mesmo resultado.

## 2. Diagnóstico

| Ponto | Situação |
|---|---|
| Recorrências calculadas, não gravadas | Correto, manter |
| Reposição conta no dia original | Correto, manter |
| Encerramento idempotente, inclusive com o app fechado | Correto; base para fechar a semana |
| Denominador da semana inteira | **Corrigir:** data de corte = hoje, com hoje inteiro |
| Média por compromisso | **Rever:** o pedido é "ocorrências feitas ÷ previstas" |
| Percentual semanal por projeto | **Falta**; o de área já existe |
| Explicação dos cálculos | **Falta**; vai em Sobre |
| Encaminhamento para o dia de reposição | Existe, mas é invisível: mostrar, permitir horário e limitar à semana |
| Faltas que atravessam semanas | **Corrigir:** fecham com a semana |
| "Descartar" | **Remover** (contraria a regra nova; D-016 é ✅, por isso precisa de decisão nova) |
| Faltas de "N× por semana" | **Corrigir:** hoje não têm chance de reposição |
| Saúde da planta baseada em faltas que acumulam | **Refazer**, porque as faltas deixam de acumular |
| Início da semana | **Implementar** e aplicar em todos os pontos acima |

## 3. Proposta

### 3.1 Percentual até a data de corte

Para cada compromisso, em cada data de corte *c* (hoje; numa semana passada, o último dia dela):

- **devido(c)** = o que precisava estar feito até o fim de *c* para nada se perder;
- **feito(c)** = o que foi feito até *c*, limitado à meta da semana.

O percentual de qualquer conjunto (semana, área ou projeto) é:

> **percentual = Σ feito ÷ Σ devido** (soma de ocorrências, não média de percentuais)

Sem nada devido, nenhum número aparece ("nada previsto até hoje").

Regras por tipo:

- **Prática de todo dia ou de dias marcados:** devido = dias marcados de início da semana até *c*, **incluindo hoje**, menos os dias neutros.
- **Atividade com data:** é devida quando a data chega (≤ *c*), incluindo hoje.
- **Atividade sem data:** fora do cálculo, como hoje. Aparece como "extra" na semana.
- **Prática "N× por semana":** nenhum dia isolado é devido. Devido = o mínimo que precisava estar feito até hoje para a meta ainda caber nos dias que restam, ou seja, meta − dias disponíveis depois de hoje, nunca menos que zero.
  - Exemplo com 3× por semana: na terça, com 5 dias pela frente, devido = 0. No sábado, com 1 dia pela frente, devido = 2.
  - O dia de hoje entra inteiro: se o mínimo vence hoje, ele já pesa hoje.
- **Feito antes da hora conta:** uma atividade de quinta concluída na terça entra nos dois lados da conta. Assim o adiantamento sobe o número e o percentual nunca passa de 100 %. Formalmente, devido = max(feito, mínimo até hoje).
- **Dia neutro** sai do devido. **Reposição feita** conta no dia original. **Atividade concluída fora do prazo** não conta como feita na semana.

Agregação por **ocorrências**:

- A semana é a soma de todos os compromissos.
- A área é a soma dos compromissos dela, incluindo as práticas e atividades dos projetos da área.
- O projeto é a soma das práticas e atividades dele.

Como tudo é soma, os níveis ficam coerentes entre si: a semana é exatamente a combinação das áreas, sem média de médias.

O custo dessa escolha: uma prática diária pesa sete vezes mais que uma atividade avulsa. É a leitura literal de "ocorrências realizadas ÷ previstas" e é o que a pessoa vê nos círculos.

Exemplo do mesmo dia:

- Situação: terça, com a semana começando na segunda.
  - Práticas: leitura todo dia; piano seg/qua/sex; corrida 3× por semana.
  - Atividades: uma na segunda (feita), uma na terça (ainda não feita) e uma na quinta.
  - Na segunda: leitura, piano e corrida feitas. Na terça, nada ainda.
- **Hoje (0.5):** média dos compromissos na semana inteira = (1/7 + 1/3 + 1/3 + 1 + 0 + 0) ÷ 6 = **30 %**.
- **Proposta:**

  | Item | Devido | Feito |
  |---|---|---|
  | Leitura | 2 | 1 |
  | Piano | 1 | 1 |
  | Corrida | 1 (feita antes da hora) | 1 |
  | Atividade de segunda | 1 | 1 |
  | Atividade de terça | 1 | 0 |
  | Atividade de quinta | 0 | 0 |
  | **Total** | **6** | **4** |

  Resultado: 4 ÷ 6 = **66 %**. À noite, com a leitura e a atividade de terça feitas, fica 6 ÷ 6 = **100 %**.

Também ficam assim:

- **Semanas encerradas** (histórico, constância e cuidado da planta) usam o corte no último dia: o resultado é a semana inteira. A constância e o crescimento continuam iguais em espírito. Só muda o peso (ocorrências em vez de compromissos).
- **O beija-flor e a chuva de flores** continuam olhando a semana inteira. Senão, fazer só o de segunda já daria chuva de flores na segunda.
- **Interface:** o número grande passa a ser o percentual até hoje, com uma linha "x de y até hoje · mais z até domingo". O que vem pela frente aparece como informação, sem pesar.

### 3.2 Transparência
- Em Ajustes → Sobre, um botão **"Como são calculadas as porcentagens"** abre uma folha, no mesmo formato do guia já existente.
- A folha explica, em linguagem simples:
  - o que entra no cálculo;
  - por que o futuro não entra;
  - como o dia de hoje conta;
  - como a prática "N× por semana" conta;
  - como funcionam projetos e áreas;
  - a fórmula;
  - o exemplo numérico acima.
- Nenhum ícone ou painel novo nas telas principais.

### 3.3 Início da semana
- Novo ajuste **"A semana começa em"**: segunda (padrão) ou domingo. Qualquer dia é possível, mas segunda e domingo cobrem o uso real e evitam grades estranhas.
- Uma função única, `Week.start(dia, ajustes)`, substitui todos os pontos fixos:
  - constância;
  - indicadores;
  - encerramento;
  - metas semanais;
  - faixa da semana em Hoje;
  - grade da aba Semana;
  - ordem dos dias nos seletores.
- O PDF do cronograma também passa a seguir o ajuste.

### 3.4 Reposições

1. **Encaminhamento automático, visível:**
   - a falta recebe o **próximo dia de reposição dentro da mesma semana**;
   - se não houver nenhum, recebe o **último dia da semana**;
   - o dia aparece na linha da reposição ("repor qua"), sem horário.
2. **O usuário ajusta:**
   - pode escolher um **horário** (opcional) e mudar o dia;
   - a escolha vai de hoje até o último dia da semana da falta. Datas depois disso não podem ser escolhidas.
3. **Prazo:**
   - o dia de reposição é o dia sugerido; o prazo real é o **fim da semana**;
   - se o dia sugerido passar, a reposição continua em Hoje como "atrasada" até o fim da semana, sem nova penalidade.
4. **Fechamento com a semana:**
   - quando a semana termina, o encerramento (o mesmo que já roda, mesmo com o app fechado) fecha toda falta aberta daquela semana como **não reposta** (novo campo `expiredOn`);
   - as repostas ficam no histórico como estão;
   - nada passa para a semana seguinte.
5. **Sem cancelar:** sai o botão "Descartar".
   - Correções continuam livres **enquanto a semana está aberta**: o usuário pode marcar feito ou neutro num dia que errou, porque o app confia em quem usa.
   - **Semana fechada fica congelada:** os dias dela não podem mais ser remarcados. Isso fecha o atalho "marcar neutro depois para apagar a falta".
6. **Prática "N× por semana":** a flexibilidade da frequência já é a reposição. Não há card de reposição.
   - Se a meta não fecha na semana, o que faltou fica registrado como **não realizado** no fechamento, com a mesma consequência no Jardim.
   - Alternativa (não recomendada): permitir duas sessões num dia de reposição, o que complica a conta "cabe nos dias que restam".
7. **Atividades:** a falta de uma atividade segue o mesmo fechamento.
   - A atividade continua não feita no projeto, para o usuário dar nova data, sem transferência automática (`dominio.md`, 4.2).
   - Só a oportunidade daquela semana fecha.
8. **Falta no último dia da semana** (ou em qualquer dia sem tempo de reposição antes do fim): não há oportunidade, e ela fecha como não reposta.
   - Por isso vale manter um dia de reposição perto do fim da semana. O padrão atual, sábado, funciona bem para quem começa na segunda.
   - Ao escolher a semana começando no domingo, o app sugere sexta ou sábado como dia de reposição.

### 3.5 Jardim
Como as faltas não acumulam mais, a "contagem de reposições perdidas" deixa de existir. Proposta, mantendo a escala de três passos e a média por área:

- **Contagem por item:** cada item (prática ou projeto) tem uma contagem de 0 a 3, calculada semana a semana desde o plantio:
  - semana com reposição não feita: +1;
  - semana limpa: −1 (a planta se recupera com cuidado);
  - semana sem nada previsto: não muda.
- **Saúde:** a média por área usa os mesmos limites de hoje: média ≥ 0,5 deixa a planta doente, ≥ 1,5 muito doente e ≥ 2,5 morta.
- **"Com sede":** continua avisando a semana corrente (falta esperando reposição ou algo já perdido).
- **Cálculo a partir do histórico:** nada de estado guardado. Abrir ou não o app não muda o resultado.
- **Diferença para hoje:** repor numa semana seguinte deixa de curar na hora. A cura vem de semanas bem cuidadas, que é a metáfora do cuidado contínuo.

## 4. Riscos para os dados e como tratar
- **Faltas abertas de semanas passadas:** a migração (esquema 5) fecha cada uma na sua semana como não reposta. A contagem semana a semana reproduz mais ou menos as marcas atuais, então a planta não morre de repente ao atualizar. Vale um teste com dados reais simulados.
- **Faltas descartadas:** continuam descartadas. Foram escolhas válidas sob a regra antiga.
- **Mudar o início da semana:** reagrupa as semanas passadas para estatística (percentuais antigos podem mudar um pouco), mas as faltas já fechadas não reabrem.
  - Na troca, as faltas abertas recebem prazo pela regra nova, nunca antes de hoje.
  - Alternativa mais rígida: a troca só vale a partir do próximo ciclo. É mais consistente, porém mais complexa.
- **Peso por ocorrências:** muda os valores de cuidado e constância das semanas passadas. O estágio da planta pode subir ou descer um degrau em quem tem muitas práticas diárias.
- **Atalhos que continuam:** pausar ou excluir uma prática ou projeto continua tirando as cobranças futuras e as abertas. Isso é intencional (D-018), porque é parar de cultivar, não fugir de uma falta. As já fechadas permanecem.
- **Testes:** os 8 cenários de `ProgressTest` precisam ser reescritos com o corte, mais cenários novos:
  - terça;
  - adiantamento;
  - N× com mínimo vencendo hoje;
  - semana começando no domingo;
  - fechamento com o app fechado várias semanas;
  - migração.

## 5. Decisões pedidas

| # | Decisão | Recomendação |
|---|---|---|
| D-028 | Percentual = Σ feito ÷ Σ devido até hoje (hoje inteiro), por ocorrências, em semana, área e projeto; substitui D-023 | Sim |
| D-029 | "N× por semana": devido = mínimo para a meta ainda caber; feito antes da hora conta (**revista na aprovação**: ver nota abaixo) | Sim (a alternativa "proporcional aos dias" cobra quem escolheu flexibilidade) |
| D-030 | Início da semana configurável (segunda ou domingo), aplicado em tudo, inclusive no PDF | Sim, com a troca valendo na hora |
| D-031 | Reposição: dia sugerido automático dentro da semana, horário opcional, ajuste até o fim da semana; fecha como não reposta no fim da semana; sem "Descartar" (substitui parte de D-016) | Sim |
| D-032 | Semana fechada congelada para remarcações | Sim |
| D-033 | "N× por semana" sem card de reposição; o que faltou na semana vira não realizado no fechamento | Sim |
| D-034 | Saúde da planta por contagem semanal 0–3 (+1 semana com reposição não feita, −1 semana limpa) | Sim |
| D-035 | Percentual semanal do projeto na tela do projeto (uma linha), separado do "x de y atividades" | Sim |

## 6. Resultado da aprovação (v0.6)

Todas as decisões foram aprovadas e implementadas na 0.6.0 (`docs/decisoes.md`). Uma mudança em relação à proposta: com várias sessões permitidas no mesmo dia, a regra "devido = meta − dias que restam" cobraria antes da hora. A regra adotada (D-029) é: até a véspera do último dia, devido = feito; no último dia, a meta inteira; perda só quando a semana acaba.
