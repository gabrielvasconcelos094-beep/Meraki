# Auditoria para a versão 0.4

Data: 08/12/2026. Base: v0.3.2 (commit 1d76b3d). Este documento registra o que foi examinado, o que
funciona e o que estava errado ou incompleto antes da atualização pedida pelo usuário
("Atualização e refinamento do Meraki").

## 1. O que existe e funciona (preservado)

| Parte | Onde | Situação |
|---|---|---|
| Áreas, projetos (5 estados), atividades, práticas com ritmo (todo dia, dias fixos, N× por semana), horários por dia | `core/model/Model.kt` | Funciona; mantido |
| Registro (`Entry`) como fonte única do que aconteceu; diário com busca | `Model.kt`, `ui/journal` | Funciona; mantido |
| Falta (`Miss`) e reposição: dias de reposição, escolha do dia, reposições perdidas (0–3) | `Week.kt` (`MakeUp`) | Funciona; ampliado |
| Semana: execução até hoje, grade de 7 dias por prática, revisão de 6 semanas | `Week.kt`, `ui/week` | Funciona; ajustado |
| Jardim: uma planta por área, 15 espécies, 5 estágios, 4 estados de saúde, replantio, humores (beija-flor, chuva, fantasma) | `Garden.kt`, `designsystem/SpeciesArt.kt` | Lógica mantida; nova ilustração |
| Foco (Pomodoro com Não Perturbe), cronograma semanal em PDF, widget Hoje | `focus`, `export`, `widget` | Funcionam; mantidos |
| Persistência: um JSON com escrita atômica; arquivo ilegível preservado; backup/restauração com cópia prévia | `data/MerakiStore.kt`, `Backup.kt` | Funciona; campos novos com valores padrão, então dados antigos continuam abrindo |

## 2. Problemas encontrados

### Registro de atividades
1. **Três estados escondidos num ciclo.** O quadradinho ciclava ✓ → ✗ → vazio e, com "perguntar o que fiz" ligado, o ✓ abria uma folha de descrição. Para marcar ✗ era preciso fechar a folha e tocar de novo, exatamente o incômodo relatado.
2. **Não havia estado neutro.** "Hoje não, sem falha" não existia; um dia de prática "N× por semana" sem sessão ficava vazio, indistinguível de esquecido.
3. **A falta não guardava o motivo.** Não havia campo para "o que impediu" nem marcadores.

### Encerramento do dia
4. **Dias sem marcação ficavam sem resultado.** Nenhuma rotina transformava o previsto e não registrado em falta. A execução da semana já contava esses dias como não feitos, mas a reposição e a planta não sabiam: a mesma omissão pesava num lugar e não no outro.
5. **Faltas de atividade "descartadas" ainda pesavam na execução de práticas diárias** (o descarte não tirava o dia do previsto).

### Datas e calendário
6. **O dia virava às 4h, não à meia-noite.** O "dia lógico" (D-005) fazia o app mostrar ontem entre 0h e 4h, o que parece o calendário "parado". Também não havia atualização da data com o app aberto: só ao voltar para ele.
7. O widget só atualizava a cada 30 min ou quando os dados mudavam; depois da meia-noite podia mostrar o dia anterior por até meia hora.

### Projetos, áreas e práticas
8. **Pausar, concluir ou arquivar um projeto não pausava suas práticas.** Elas continuavam sendo cobradas na semana, na planta da área e no widget.
9. **Excluir uma atividade ou um projeto deixava faltas abertas órfãs** na reposição (de algo que não existe mais).
10. **Não havia meta.** O projeto tinha só descrição; a diferença entre *frequência* (o ritmo da prática) e *objetivo* (o que se quer alcançar) não aparecia em lugar nenhum.
11. **Nomenclatura.** "Prática" e "Atividade" aparecem lado a lado sem dizer a diferença (uma se repete, a outra é feita uma vez). O usuário chama práticas diárias de "atividades diárias", sinal de que os nomes não explicam a função.

### Interface
12. Estilo único em pixel art; ícones, fontes, painéis e plantas fixos nesse estilo. Sem lugar para trocar de estilo.
13. O ícone do app ainda é o provisório.

## 3. O que muda no modelo de dados (schema 2 → 3)

Todas as mudanças são **aditivas, com valores padrão**: um arquivo ou backup antigo abre sem migração
manual, e nada existente é apagado.

| Mudança | Para quê |
|---|---|
| `Skip` (novo): dia neutro de uma prática ou atividade, com observação | Estado cinza "—" |
| `Miss.note`, `Miss.tagIds`, `Miss.auto` | Motivo, marcadores e se a falta veio do encerramento automático |
| `Tag` (novo): marcador de obstáculo, criado pelo usuário e reutilizável | Estatísticas de obstáculos |
| `Project.goal` (`Goal`: qualitativa, concreta ou quantitativa) | Meta separada da frequência |
| `MerakiData.closedThrough` | Até que dia o encerramento automático já rodou (evita duplicar e evita cobrança retroativa) |
| `Settings.dayStartHour` (padrão 0 h) e `Settings.style` (padrão orgânico) | Virada do dia e estilo visual |

## 4. Plano executado

1. Registro em três estados numa única folha; marcadores; estado neutro respeitando o ritmo.
2. Encerramento automático idempotente, rodando ao abrir o app, ao voltar a ele, na virada do dia com o app aberto e quando o widget atualiza.
3. Virada do dia à meia-noite (ajustável) e relógio interno que acompanha a data com o app aberto.
4. Meta do projeto; textos e seções que explicam área, projeto, meta, prática, atividade e registro.
5. Estilo minimalista orgânico escandinavo como padrão, pixel art preservado como opção.
6. Plantas redesenhadas em ilustração vetorial, com a mesma lógica de estágios e saúde.
7. Testes de regras de negócio, fluxos e capturas; APK.
