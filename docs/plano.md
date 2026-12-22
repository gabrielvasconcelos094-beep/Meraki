# Meraki — Plano de desenvolvimento

Cada etapa é pequena, testável e termina em algo verificável. Do fim da Fase 2 em diante, cada etapa termina também num **APK instalável**.

## Fase 0 — Conceito e design ✅

- [x] Modelo de domínio e glossário (`dominio.md`)
- [x] Validação de cinco cenários reais (`cenarios.md`)
- [x] Protótipos visuais comparativos (quadro "Meraki — Direções visuais")
- [x] Registro de decisões (`decisoes.md`)
- [x] **Aprovação:** direção B escolhida; demais decisões delegadas e registradas (D-010 a D-012)
- [x] Refinamento da direção escolhida ("Jardim refinado", D-011): Hoje claro e escuro, Projeto, Projetos, Diário, captura, tempo e sistema; *tokens* em `design.md`

## Versão 0.2 — visual em pixel art ✅

- [x] Redesenho completo (D-015): plantas em vasos, canteiros, cena do jardim, faixa do Hoje, ícones e navegação em pixels
- [x] Correção: criar projeto dentro de uma área (a tela do projeto recém-criado voltava sozinha); botão "+" em cada área e canteiro vazio tocável
- [x] Testes de fluxo cobrindo o botão "+" da área

## Versão 0.1 — app utilizável ✅

A pedido do usuário, as fases 1 e 2 foram entregues juntas como uma fatia vertical completa:

- Áreas, projetos (estados, cores, descrição), atividades (data planejada, prazo, notas), práticas (ritmo semanal, dias fixos ou diário) e registros.
- Hoje: semana navegável, práticas do dia com flor, atividades do dia, "De dias anteriores" (sem arrastar sozinho) e prazos próximos.
- Projetos por área, "A organizar", detalhe do projeto com progresso, práticas, atividades e registros.
- **Jardim** (D-014) e Diário.
- Captura rápida pelo botão + (atividade, prática, registro, projeto).
- Backup e restauração em Ajustes (D-013).
- Testes: domínio (constância, jardim, dia lógico), repositório, backup de ida e volta, fluxos pela interface e capturas de tela.

## Versão 0.3 — semana, reposição e jardim por área ✅

Ideias do usuário e de um amigo (D-016): aba Semana com círculos por dia e comparação semanal, falta e reposição com dias escolhidos, planta por área (15 espécies) que adoece e pode morrer pela média da área, provocações desligáveis (fantasma, beija-flor, chuva de flores, sino da vergonha), diário ao concluir com busca, abreviações, horários, Foco com silêncio pelo modo do Android, quadro semanal em PDF e widget Hoje.

### 0.3.1 — auditoria e correções

- Horário, duração, abreviação, horários por dia e área se perdiam ao salvar (as folhas copiavam só os campos antigos); por isso o PDF saía vazio. Agora o formulário passa inteiro (`fromForm`), com teste de interface.
- PDF: desenhado por inteiro antes de gravar; faixa "sem hora" por dia e práticas "N× por semana" na legenda; abre ao salvar.
- Dias de reposição à vista na aba Semana; na falta, escolha entre os próximos 7 dias (★ = dia de reposição).
- Desfazer ou apagar uma reposição devolve a falta; não se marca sessão em dia futuro; atividade marcada "não fiz" continua contando na execução da semana.
- Foco: a pausa não vira registro; abrir as configurações do modo funciona em mais aparelhos; fim pelo alarme aparece na tela.
- Widget: práticas "N× por semana" aparecem como "livre" até fechar a cota.

### 0.3.2 — marcar "não fiz" e cronograma semanal

- Não dava para marcar ✗ fora da aba Semana: o quadradinho só alternava feito/vazio, e o "não fiz" da atividade a tirava do dia. Agora todo quadradinho cicla ✓ → ✗ → vazio, o ✗ aparece em vermelho e a falta vai para a reposição; testes de interface para prática e atividade.
- O PDF passa a ser o cronograma semanal fixo (`Schedule.of`), não o registro da semana; tela "Cronograma semanal" com prévia, lista de dias e horários e exportação.

## Versão 0.4 — atualização e refinamento ✅

Auditoria em `docs/auditoria-0.4.md`; decisões D-017 a D-022.

1. Registro em três estados numa folha (feito, não feito com motivo e marcadores, neutro).
2. Encerramento automático do dia, idempotente, respeitando o ritmo das práticas.
3. Virada do dia à meia-noite (ajustável) e data que acompanha o relógio, também no widget.
4. Marcadores de obstáculo, com gestão em Ajustes e estrutura para estatísticas.
5. Meta do projeto (qualitativa, concreta ou quantitativa) e textos que explicam cada conceito.
6. Estilo orgânico escandinavo como padrão; pixel art preservado como opção; ícone com a logo.
7. Plantas, jardim, faixa do Hoje, canteiros e PDF em ilustração vetorial.
8. Correções: projetos pausados ou concluídos não cobram mais; faltas órfãs ao excluir; descarte tirado do previsto.

## Versão 0.5 — metas, percentuais honestos e jardim mais rico 🟡

Auditoria em `docs/auditoria-0.5.md`; decisões D-023 a D-027.

1. Metas por período (semana, mês, datas), com status e histórico; migração da meta antiga.
2. Percentuais em três partes (feito, perdido, em aberto) e indicadores separados; os oito cenários testados.
3. Estado "com sede" no jardim, sem punir o que ainda cabe na semana.
4. Jardim orgânico redesenhado: profundidade, céu, colinas, caminho, plantas com folhas e flores detalhadas.
5. Compartilhar o jardim como imagem.
6. Regra única de cor e paleta com 19 cores.
7. Exemplo de literatura no guia.

### 0.5.1 — jardim e plantas redesenhados

- Folhagem pintada folha a folha (`Foliage`): cada cacho de copa tem dezenas de folhas em cinco tons (sombra azulada, luz quente), copas montadas em grade com borda ondulada, galhos visíveis nos vãos, cachos de trás mais escuros.
- Árvores, roseira, begônia, girassol (sementes em espiral), margaridas, lírios, cacto (gomos e aréolas) e alecrim-dourado refeitos; sem brilhos de jogo.
- O jardim virou um jardim cercado: muro de reboco com pilares, portão de madeira, buganvília, varal de luzinhas (acesas à noite), canteiro de flores ao pé do muro, gramado aparado, caminho de pedras até o portão, canteiro de terra sob cada planta e arbustos floridos em primeiro plano. À noite as plantas recebem o luar.

## Versão 0.6 — percentuais até hoje e reposição dentro da semana ✅

Análise em `docs/analise-0.6.md`; decisões D-028 a D-035 (aprovadas).

1. Percentual = feito ÷ devido até hoje, por ocorrências, em semana, área e projeto; o futuro aparece à parte.
2. "N× por semana": várias sessões no mesmo dia, nada cobrado antes do último dia, nada perdido antes do fim da semana.
3. Explicação em Ajustes › Sobre › "Como são calculadas as porcentagens", com exemplo.
4. Reposição automática dentro da semana, com dia e horário ajustáveis; encerra no fim da semana sem passar adiante; sem descarte.
5. Primeiro dia da semana (segunda ou domingo) em Ajustes, aplicado em tudo, inclusive no PDF.
6. Semanas encerradas ficam como ficaram; atividade atrasada ainda pode ser feita hoje.
7. Saúde da planta por semanas (dívida 0–3, recuperação gradual); percentual semanal na tela do projeto.

### 0.6.1 — correções

- Widget voltou a carregar: o layout das linhas usava um componente que widgets não aceitam (teste novo aplica as RemoteViews como o launcher faz).
- Quadradinhos da semana nas práticas com as cores do registro (verde feito, vermelho não feito, cinza neutro), um por dia da prática; nas "N× por semana", um por sessão da meta.
- Reposição remarcada (na 0.5) para depois do fim da semana passa a aparecer no último dia dela, em vez de sumir.

### 0.6.2 — reposição no dia escolhido

- No Hoje, ao tocar num dia que ainda vem (o dia de reposição, por exemplo), aparecem as reposições marcadas para ele; a faixa da semana marca esses dias com um ponto. Repor continua contando no dia em que se repõe.

### 0.7.0 — jardim mais vivo, plantas nos projetos e toque com sensação

- **Gramado** (estilo orgânico, também na imagem compartilhada): degradê com neblina ao longe, manchas de sol e sombra, ondulações, lâminas curvas em quatro tons (mais densas e maiores na frente), touceiras que passam sobre o meio-fio, trevos, dentes-de-leão, pedrinhas e folhas secas, sombra projetada de cada planta e pontos de luz entre as folhas.
- **Projetos:** o canteiro de madeira saiu; o cartão e o cabeçalho mostram a planta da área (D-036 🟡).
- **Microinterações:** botões, chips e o círculo de registro afundam ao toque e dão um estalinho tátil; o círculo pula ao registrar e muda de cor suavemente; as barras de progresso animam.

### 0.8.0 — Balanço com análises (D-037 a D-040 🟡)

- **Marcadores**, **Por item** e **Horários** dentro do Balanço, com período e área; amostras pequenas aparecem em cinza e sem conclusão.
- **Histórico de horários** (esquema 5): cada mudança de horário de uma prática é guardada; o passado anterior ao histórico fica como desconhecido.
- Testes: reconciliação com a porcentagem da Semana, Wilson, histórico, migração e restauração de backup antigo, fluxo pela interface e capturas (`balanco-*.png`).

### 0.8.1 — decisões aprovadas e projetos sem abreviação

- D-036 a D-040 aprovadas. D-041: projetos usam o nome completo; abreviação só em práticas e atividades (migração 5 → 6 preserva o que já aparecia).

### 0.11.0 — Cronograma arrastável e telas mais intuitivas (D-059 e D-060 🟡)

- Cronograma: grade em que se arrastam os blocos (hora, dia e término), com desfazer; a folha impressa continua na outra vista. Regras em `ScheduleEdit` (`:core:model`), gesto em `ui/schedule/ScheduleGrid`, testado em `ScheduleDragTest`.
- Ajustes em índice com páginas, Semana com o cronograma e as quatro abas à vista, formulários com o opcional recolhido.
- Falta experimentar o arraste num celular de verdade.

### 0.10.0 — Pousio de uma ou duas semanas, limites configuráveis e Jardim ilustrado como padrão (D-055 a D-058 🟡)

- **Pousio:** 7 ou 14 dias, tudo opcional e à vista; `isRunning` diz o que aparece, `isCharged` o que é cobrado.
- **Recompensas e saúde:** `RewardLimits` e mínimo da semana em Ajustes; a dívida passa a ser da área, não de cada coisa.
- **Frequência:** semanas encerradas usam a frequência da época (`asOf`).
- **Esquema 9:** ver `Migrations`.
- **Visual:** o quintal do Jardim ilustrado (muro, buganvílias, gramado, varal de luzes) passa a ser também a faixa do Hoje, com o céu da hora, e o fundo do Foco (`OrganicScenes.Yard`). À noite, luar atrás das plantas, etiquetas escuras e lua crescente. Vagalumes, borboletas, beija-flor redesenhado e chuva de flores numa só tela animada (`GardenLife`), sobre a cena guardada em imagem (`CachedScene`); com as animações do sistema desligadas, tudo fica parado. Trilho das barras na cor do projeto; o conteúdo se desfaz atrás da barra de navegação; avisos de saúde com mais contraste; ícones das recompensas em Ajustes; o cartão da planta separa "semana passada" de "esta semana". Begônia (folhas em asa, uma a uma, e cachos pendentes) e flamboyant (copa em flor no auge) redesenhados; as demais espécies não mudaram. As cenas são pintadas fora da linha principal e as últimas quatro ficam guardadas.
- **Testes:** `RespiteTest`, `CareLimitTest`, `FlowTest`, backup. Nada testado em aparelho.

### 0.9.12 — Pousio e tolerância do jardim (D-053 e D-054 🟡)

- **Pousio:** períodos em `MerakiData.respites` (só se acrescenta). `isActive(item, dia)` passa a considerar o repouso; `isCharged` separa a rega mínima. Sem falta, reposição, área parada, fantasma ou vergonha. Limite de 7 dias em qualquer janela de 28.
- **Telas:** Ajustes › Pousio (folha com período e escolha por prática e projeto), faixa no Hoje e no Jardim, dias em repouso na Semana, "não feito" desligado em dia de pousio.
- **Tolerância:** `toleranceHistory`; a escolha vale da semana seguinte em diante, sem recontar o passado.
- **Testes:** `RespiteTest`, `ToleranceTest`, backup e fluxo de interface; capturas `pousio-*.png`. Nada testado em aparelho.

### 0.9.11 — volumes individuais confiáveis, horários exatos e árvores com identidade própria (D-049 a D-051 🟡)

- **Volume individual (D-049):** a barra de cada som guardava a primeira versão do seu callback e as linhas não tinham chave (podiam mexer no som que ocupava a linha antes); as duas coisas foram corrigidas. Não consegui reproduzir a falha só com a primeira causa no Robolectric, então registro como **causa provável, não confirmada**. A causa **confirmada** por medição: o limitador do mixer abaixava o conjunto pela potência total, de modo que baixar um som fazia os outros subirem e o som parecia não baixar (em misturas de 4+ sons os degraus quase não mudavam o total). Agora o limitador depende do número de vozes audíveis, não dos volumes. Cada som lembra o último volume (`Settings.soundVolumes`) ao sair e voltar da mistura.
- **Horários exatos (D-050):** `Occurrence` ganhou a duração; o Balanço agrupa por intervalo exato (início–término), sem faixas, com melhor horário só quando a amostra basta e a diferença é segura; cada período de horário mostra seus intervalos; texto dos horários mostra início e término. O histórico por prática já existia (`ScheduleRecord`) e foi mantido, sem migração. Atividades guardam o horário de quando foram feitas ou falharam (`plannedStart/plannedMinutes` em `Entry` e `Miss`); mudar o horário de hoje depois de o dia já estar decidido vale a partir de amanhã.
- **Jardim ilustrado, chão (0.9.11):** as folhas de bananeira, o hibisco e a helicônia do pé de toda planta foram trocados por cobertura de chão natural: folhas caídas deitadas (achatadas), sem contorno, com sombra de contato, em tons puxados para o gramado, algumas por cima da base do tronco; pétalas caídas nos ipês, na cerejeira e no flamboyant; florzinhas miúdas por semente. Vale para todas as espécies. Nomes longos nas etiquetas do jardim quebram em duas linhas.
- **Salgueiro (refeito a partir de referências):** copa em cortinas verticais de topo arredondado, com fios e franja na barra, camada de trás mais escura, tronco inclinado e galhos finos à vista; a cortina do meio é mais curta para o tronco aparecer. Nos três estilos.
- **Árvores (D-051):** salgueiro com cortina contínua que nasce da superfície da copa; carvalho largo, de lóbulos, tronco grosso com raízes; cerejeira achatada em três andares com ramos à vista e casca avermelhada; ipê de copa alta e estreita com flores em trompeta. Demais espécies inalteradas (conferido por comparação das imagens).
- **Área parada (D-052 🟡):** conferido que pausar um projeto e começar outro na mesma área mantém a planta saudável (a dívida do pausado sai da conta). Corrigida a lacuna oposta: área sem nada em andamento agora piora semana a semana (doente, muito doente, morta) e o texto da lista diz "nada em andamento na área".
- **Rodada final de revisão:**
  - plurais de verdade nos textos com número: "0 de 1 atividade", "1 minuto restante", "1 de 1 devido", "1 perdida", "+1 atividade sem data…", "1 de 3 ficou para trás". O resumo do backup passou a "Áreas: n · projetos: n…", sem depender de plural. Em pt-BR o Android põe o 0 no singular ("0 registro"); o helper `plural` leva o zero para o plural em todo o app (`PluralsPtTest`);
  - plantas no estilo certo: miniaturas, planta do Foco e faixa do Hoje liam o estilo de um campo global na hora de desenhar e podiam sair no desenho do Orgânico estando no Jardim ilustrado (ou ficar no estilo antigo depois de trocar em Ajustes). Agora leem o estilo da composição;
  - atividade feita ou perdida **sem horário** guarda essa foto: se ganhar um horário depois, o passado continua sem horário (D-050). Uma falta antiga, sem foto, ganha a foto quando é marcada de novo;
  - lint sem erros: textos lidos fora do tema de configuração, pedido de notificação só no Android 13+, e animações do fantasma e da vergonha que não recompõem a cada quadro;
  - fantasma pixel com barra em quatro ondas arredondadas;
  - captura nova `garden-nomes-longos-claro`: nome de área longo quebra em duas linhas sem cobrir os vizinhos;
  - código morto removido (`Insights.Band`/`byBand`, substituídos pelos intervalos exatos).

### 0.9.10 — árvores redesenhadas e histórico que não se apaga (D-048 🟡)

- **Salgueiro e palmeiras refeitos** nos três estilos: o salgueiro tem cortina em duas camadas (atrás e na frente do tronco), as palmeiras têm frondes com curvatura e folíolos caídos, tronco afilado e anelado, coqueiro com cocos e palmeira-real com coluna clara e coroa verde; carvalho e cerejeira ajustados.
- **Auditoria de três anos de uso** (`LongTermTest`): arquivar, concluir ou pausar um projeto (ou pausar uma prática) fazia **sumir retroativamente** todas as semanas dele da aba Semana, do Balanço, das séries e do jardim, porque "em andamento" era julgado pelo estado de hoje. Reativar fazia o contrário: o período parado virava dias perdidos.
- **Correção (D-048):** `Project.dormantSpans` e `Practice.pausedSpans` registram os períodos; `Progress`, `Insights`, `DayClose` e `Timetable` julgam cada dia pelo estado daquele dia. Migração 7 → 8 data os itens já encerrados pelo dia seguinte à última atividade deles (não pela última edição, que inventaria faltas). O Balanço passa a listar projetos arquivados e a mostrar suas semanas. Projeto arquivado não deixa a planta doente (dívidas só dos itens em andamento), mas o histórico dele continua no cuidado acumulado e nas séries.
- Arquivados nunca saíram dos dados nem do backup (arquivar não apaga); o que faltava era o histórico aparecer. Teste de carga: 12 práticas diárias por três anos (≈10 mil registros) fecham as análises em cerca de 2 s no computador.

### 0.9.9 — dez plantas novas, nos três estilos (D-047 🟡)

- Árvores: **salgueiro** (cortina de ramos pendentes), **carvalho** (copa larga, bolotas no auge), **cerejeira** (cobre-se de flores rosadas), **coqueiro** (frutos) e **palmeira-real** (flores cremes sob a coroa). Goiabeira já existia e não foi duplicada; carvalho foi pedido duas vezes e entra uma só.
- Flores (escolhidas por mim, com silhuetas bem diferentes): **tulipas** (cálice), **lavanda** (espigas), **hortênsias** (bolas de florzinhas), **papoulas** (taça vermelha com miolo escuro) e **orquídeas** (haste arqueada com flores-borboleta).
- Desenhadas em Orgânico, Jardim ilustrado (mesma pintura vetorial, com cores tropicais) e Pixel; cenas de cuidado, imagem do jardim e widget usam as mesmas funções.
- As 15 espécies originais mantêm a ordem; quem nunca escolheu planta continua com a mesma de antes (o sorteio só usa as 15 primeiras). Teste cobre isso e a correspondência entre as chaves do domínio e do desenho.

### 0.9.8 — tema claro/escuro à escolha

- Ajustes › Tema: Automático (segue o celular, como antes), Claro ou Escuro (`Settings.themeMode`); as barras do sistema acompanham. O widget continua com cores claras.

### 0.9.7 — widget ajustável, foco de 30 min, horários com início e término, minutos exatos

- Ajustes › Widget: tamanho do texto de 80% a 170% (`Settings.widgetTextPercent`; textos e a largura da coluna da hora acompanham).
- Foco: 30 min entre as opções e como padrão (migração 6 → 7 leva o 25 do padrão antigo para 30); "Outro" aceita qualquer duração (1–240 min).
- Horário de práticas (por dia) e de atividades: escolhe-se o início e o término, não a duração; mexer no início leva o término junto. Término antes do início é recusado com aviso.
- "Tempo dedicado": além das opções, "Outro" aceita minutos exatos.

### 0.9.6 — mistura de até 8 sons e níveis visuais nos botões

- A mistura do ambiente sonoro aceita até 8 sons (antes 3). O mixer abaixa o conjunto quando a soma passa de ~4 camadas em volume médio, para não distorcer.
- Botões em três níveis: principal (pílula cheia), sub-opção (retângulo menor, contorno e tom suave) e filtro (sem contorno), com os níveis de baixo recuados e ligados ao de cima por um fio de cor (`Chip(level)`, `SubLevel`). Aplicado no Balanço (aba › visão › período/área) e na folha de sons (grupo › som). Outras telas mantêm o nível principal.

### 0.9.5 — catálogo de sons substituído pelo pacote do usuário (D-044 🟡)

- 60 gravações novas, em 8 grupos, no lugar de todas as anteriores (inclusive os pássaros sintetizados). Laços refeitos sem o fade das pontas; nivelamento e memória (`LoopCache` por orçamento) ajustados; folha de sons com chips que quebram de linha.
- Pendente: o usuário confirmar a licença/origem dos arquivos e ouvir no aparelho (`docs/sons.md`).

### 0.9.4 — ambiente de castelo: animais e trovões, painel em folha (D-044 🟡)

- Botão "Configurar ambiente sonoro" abre uma folha com os sons; a tela de foco fica curta e o "Começar" à vista.
- Novos sons: Trovões e raios, Lobos, Corujas, Corvos, Grilos (domínio público/CC0, `docs/sons.md`). Grupo novo "Animais".
- Troca de som: a fila de aquecimento deixou de atrasar a aplicação da escolha.

### 0.9.3 — botões do som mais rápidos e chuva nova (D-044 🟡)

- Tocar num som não trava mais a tela nem espera: o carregamento sai da tela e do áudio, os sons do grupo à vista são preparados antes, a troca leva 0,3 s e o estado "tocando" vem do próprio motor de som.
- A prévia não liga o serviço em primeiro plano (só a sessão de foco liga).
- Chuva e chuva no telhado trocadas por gravações CC0 do OpenGameArt (`docs/sons.md`).

### 0.9.2 — sons em OGG, chuva corrigida, escolha de som e fonte pixel (D-044 🟡)

- Os 12 loops passam de WAV (≈15 MB) para OGG (≈1,7 MB), decodificados no aparelho. Nivelamento refeito: mede só o que é audível, limita o pico e suaviza as gotas mais fortes (a chuva estourava).
- Escolha de som: um por vez por padrão; tocar num som já o toca e troca o anterior; "Misturar vários sons" volta ao modo de até 3 camadas.
- Pixel: Pixelify Sans trocada por Jersey 15 (letras e números mais legíveis), com tamanhos ajustados; vale também para o widget, o PDF e a imagem do jardim.

### 0.9.1 — sons do usuário no lugar dos sintetizados (D-044 🟡)

- Os 12 loops enviados pelo usuário (fogueira, caverna, cidade à noite, vento do deserto, masmorra, floresta, noite, oceano, chuva no telhado, chuva, rio, vento) substituem todos os sons sintetizados, exceto os pássaros. Grupos: Natureza, Aconchego e Lugares.
- Nivelamento de volume e emenda do loop no aparelho; arquivo inválido vira silêncio. Sons antigos guardados nas configurações ou favoritos são ignorados.
- APK ≈15 MB maior (WAV sem compressão); ver `docs/sons.md`.

### 0.9.0 — foco com ambiente sonoro e cuidado da planta (D-044 a D-046 🟡)

- **Ambiente sonoro**: 15 sons sintetizados no aparelho (substituídos na 0.9.1), até 3 ao mesmo tempo com volume próprio e geral, combinações favoritas, prévia ("Ouvir") e "Sem som" como padrão. Toca com a tela apagada (serviço de mídia em primeiro plano, notificação do foco com "Parar som", foco de áudio, pausa ao desligar os fones). Café, biblioteca e música clássica ficam para quando houver gravações livres ou licenciadas.
- **Cuidado da planta**: a tela de foco mostra a planta real da área da atividade (a mesma do Jardim) numa cena com luz, rega, terra, folhas e brisa, em três linguagens: Orgânico (vetor suave), Pixel (quadros em passos) e Jardim ilustrado (guache tropical com beija-flor). Simbólico: não altera planta, registro nem Jardim. Planta com sede começa pela rega, doente pelas folhas, morta só recebe luz e brisa; atividade sem área mostra um canteiro vazio.
- Movimento reduzido (escala de animação do sistema = 0) mostra quadros parados; as cenas só animam com o app visível.
- Configurações novas (`soundMix`, `soundMaster`, `soundFavorites`, `soundOnBreak`) entram no backup, sem mudar o esquema.

### 0.8.2 — Projetos, Jardim e Sobre

- Projetos: "Nova área" e "Novo projeto" passam para o topo da tela (antes ficavam depois de todas as áreas).
- Jardim: faixa de flores e capim alto no primeiro plano (mais cheia conforme o cuidado) e raios de sol leves sobre o gramado, de dia.
- Sobre: significado da palavra grega Meraki ligado ao objetivo do app, nome e e-mail do criador (o e-mail abre o app de e-mail; sem permissão de internet).

### 0.8.6 — plantas e árvores do Jardim ilustrado refinadas: o cenário do jardim passou a usar o modo tropical (antes só os cartões usavam), com hibisco nos pés, contornos de tinta em troncos e cacto, alecrim e begônia ajustados (D-042).

### 0.8.5 — copas das árvores tropicais sem folhas soltas no alto (D-042).

### 0.8.4 — plantas tropicais e pixel mais limpo

- Jardim ilustrado ganha cores tropicais quentes, plantas e flores próprias (folhas de bananeira, helicônia, hibisco) e cena com muro pêssego e gramado esmeralda (D-042).
- Pixel: folhagem em tufos em vez de ruído; girassol com folhas apontadas (D-043).

### 0.8.3 — Jardim ilustrado

- Terceiro estilo de aparência (D-042): paleta, contornos de tinta e cena do jardim em luz dourada. Capturas `*-ilustrado-*`.

### 0.12.0 — Dados mais seguros, lembretes, seções e linha do tempo (D-061 a D-065 🟡)

- ✅ Cópias automáticas no aparelho, recuperação de arquivo ilegível, aviso de gravação que falha e lembrete de backup.
- ✅ Desfazer exclusões; formulários que não perdem o que foi escrito; Diário completo e paginado.
- ✅ Lembretes por atividade e por prática, com "Feito" na notificação.
- ✅ Seções nos projetos e checklist nas atividades (esquema 10).
- ✅ Linha do tempo no Hoje; valor exato nas metas com número; letra grande e botões maiores.
- ✅ Velocidade com anos de uso: as contas do jardim com três anos de registros intensos caíram de cerca de 5 s para menos de 0,1 s, sem mudar nenhum resultado (`SpeedTest`).

## Próximos passos

- Uso real e ajustes a partir da experiência do usuário.
- Aprovação das decisões ainda 🟡 (D-055 a D-065).

## Plano original (referência)

### Fase 1 — Fundação

O objetivo é um app que abre, com o sistema de design, o banco e o backup prontos e testados.

1. ✅ **Esqueleto:** projeto Gradle (catálogo de versões), módulos `:app`, `:designsystem`, `:core:model`; tema Jardim com fontes embutidas; três abas navegáveis com estados vazios; dia lógico testado; GitHub Actions gerando o APK e publicando pré-lançamentos. (ktlint/detekt adiados para quando houver mais código.)
2. ⏳ **Sistema de design** (capturas de tela com Roborazzi já funcionando, referências em `app/screenshots/`): *tokens*, tema claro/escuro, fontes embutidas, componentes básicos (texto, botões, linha de atividade, cartão de prática, marcador de projeto), catálogo visual com testes de captura de tela.
3. **Domínio em Kotlin puro:** entidades, ritmo e constância, dia lógico, critério de progresso, com testes unitários.
4. **Persistência:** esquema Room v1, DAOs, repositórios, esquema exportado, testes de DAO.
5. **Backup e restauração:** exportação e importação ZIP/JSON, prévia, teste de ida e volta.

### Fase 2 — Ciclo principal (início do uso real)

1. Áreas e projetos: criar, editar, cores, estados.
2. Seções e atividades: criar, ordenar, checklist.
3. Hoje (lista): plano do dia, concluir → registro, pendências.
4. Captura rápida ("A organizar").
5. **APK 0.1**: primeira versão para uso diário, com backup.

### Fase 3 — Práticas e Diário

Práticas com ritmo e constância; registro manual; o Diário; o detalhe do projeto com progresso e trama.

### Fase 4 — Tempo

Linha do tempo, prazos próximos, lembretes, dia lógico configurável, revisão de pendências.

### Fase 5 — Refinamento

Estatísticas, movimento, widget, acessibilidade, polimento visual.
