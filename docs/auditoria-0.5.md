# Auditoria 0.5 — percentuais, jardim e metas

Data: 08/12/2026. Critério do usuário: "os percentuais precisam representar honestamente o progresso, e o comportamento do jardim precisa ser coerente com os registros reais."

## 1. Problemas encontrados

1. **Percentual inflado (caso dos ~40 %).** Práticas "N× por semana" ainda não cumpridas saíam do previsto no começo da semana, enquanto as cumpridas entravam: quem mantinha só uma prática via um número alto. Ex.: 3 feitas de 5 esperadas = 60 %, quando o plano real (4 práticas) estava 25 % feito.
2. **Atividades sem data concluídas** entravam no numerador sem estar no previsto.
3. **Um número só misturava** práticas, atividades e sessões, sem dizer o que estava perdido e o que ainda era possível.
4. **Jardim lento**: a saúde só reagia depois que a oportunidade de reposição passava; uma prática semanal dois dias sem sessão parecia perfeitamente saudável.
5. **Constância ignorava dias neutros** e semanas parciais.
6. **Cores repetidas**: práticas dentro de projetos guardavam o padrão "sálvia", e o quadro, o PDF e o widget liam essa cor, não a do projeto. Paleta de 12 cores, poucos tons intensos.
7. **Meta única** por projeto, presa ao prazo do projeto.

## 2. Novo cálculo (`core/model/Progress.kt`)

Cada compromisso da semana vira um placar `Tally(alvo, feito, perdido)`; **em aberto** = alvo − feito − perdido, e nunca é cobrado.

- **Prática N× por semana**: alvo = ⌊N × dias ativos / 7⌋ (dias ativos: desde o início da prática, dentro da semana). Feito = sessões (até o alvo). Perdido = alvo − feito − dias disponíveis, mínimo 0; dia disponível = hoje em diante, sem sessão, sem neutro e sem "não feito" explícito.
- **Prática em dias marcados / diária**: alvo = dias previstos menos neutros e faltas descartadas; perdido = dias previstos já passados sem sessão.
- **Atividade**: entra no plano se tem data na semana (ou uma falta não descartada na semana). Feita se concluída até hoje; perdida se há falta ou o dia passou; senão em aberto. Neutro no dia a tira do plano.
- **Plano da semana** = média dos compromissos, cada um com peso igual (fração feita de cada um). `Share` traz feito, perdido e em aberto, arredondados para baixo. **Sem compromisso, sem número** (`null`).
- Indicadores separados na aba Semana: plano, práticas, atividades e extras (atividades sem data concluídas), cada um com sua barra.

## 3. Os oito cenários (`ProgressTest`)

| # | Cenário | Resultado |
|---|---|---|
| 1 | 4 práticas (3×, 4×, 2×, 3×), só a primeira cumprida | quinta: 25 % feito, 0 % perdido, 75 % em aberto; domingo encerrado: 25 % feito, 75 % perdido |
| 2 | exatamente a frequência (4×, 4 sessões) | 100 % |
| 3 | 5 atividades, 2 feitas, 2 dias passados, 1 por vir (sexta) | 40 % feito, 40 % perdido, 20 % em aberto |
| 4 | dias neutros | 3×/semana com 2 neutros: alvo 3, feito 2, perdido 0 (ainda há dias); dias marcados com segunda neutra: alvo 2 |
| 5 | meta mensal alcançada, atividades não | meta "alcançada"; plano 50 % (a meta não esconde o não feito) |
| 6 | constante, meta não atingida | práticas 100 %; meta 30 %; mensal vira "não alcançada" ao fim do mês, personalizada vira "atrasada" |
| 7 | muitas atividades numa área, poucas noutra | área A 50 %, área B 100 %, plano 57 % (4 de 7) |
| 8 | prática começa no meio da semana | 4× desde quinta → alvo 2; começando no domingo → sem número; dias marcados desde quarta → alvo 2 |

## 4. Jardim

- Novo estado **Com sede** entre saudável e doente: a área tem perdido > 0 na semana, ou ao menos 25 % dos itens com uma falta recente ainda aberta. As folhas caem e perdem cor (estilo orgânico); a frase da planta explica por quê.
- Doença continua vindo das reposições perdidas (sem mudança de limiares), para não exagerar.
- Uma prática semanal ainda alcançável **não** dá sede: só o que já não cabe na semana conta.

## 5. Metas

Várias por projeto, cada uma com período (semana, mês, datas escolhidas) e status calculado: em andamento, atrasada (só personalizada, depois do fim), não alcançada (semana/mês encerrados) e alcançada. As passadas ficam no histórico; "repetir" cria a mesma meta no período atual. A meta antiga vira `goals[0]` (personalizada, do início do projeto ao prazo) por `Migrations.upgrade`, ao abrir e ao restaurar backup.
