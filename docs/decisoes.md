# Meraki — Registro de decisões

Cada sessão de desenvolvimento começa sem memória das anteriores. Este registro evita redecidir o que já foi decidido.

**Estados:** ✅ aprovada · 🟡 proposta (aguardando aprovação) · ❌ rejeitada · 🔁 substituída

Para mudar uma decisão aprovada, registre uma nova entrada que a substitui; não apague a antiga.

> Em 06/12/2026 o usuário escolheu a direção visual B, informou que usa Android 17 e delegou as demais decisões ao julgamento técnico do desenvolvimento ("faça o que considerar melhor para a proposta do Meraki"). As entradas D-002 a D-008 e D1–D8 de `dominio.md` foram aprovadas nessa base.

---

## D-001 · Identidade e escopo ✅

O Meraki é um caderno de ofício para projetos pessoais de longa duração, organizado em três verbos: intencionar, planejar e registrar. Escopo do MVP, itens adiados e lista do que não fazer: `dominio.md`, seção 8.

- *Origem:* análise inicial, aprovada pelo usuário.
- *Adiado por decisão do usuário:* biblioteca científica e observações científicas na interface, para depois do MVP.

## D-002 · Modelo conceitual ✅

Área → Projeto → Seção → Atividade, com Práticas vinculadas e Registro transversal. "Meta" é critério de progresso do projeto, não um nível. Detalhes em `dominio.md`; validação em `cenarios.md`.

Inclui as mudanças vindas dos cenários:

- estado **Planejado**;
- critério de progresso por **posição**;
- promover atividade a projeto;
- mover prática entre contêineres.

## D-003 · O dia: um modelo, duas vistas ✅

Ordem sempre presente e hora opcional por atividade. Vistas **Lista** (com modo Foco) e **Linha do tempo**. Sem transferência automática de pendências. `dominio.md`, seções 4 e 5.

## D-004 · Stack técnica 🔁 (substituída por D-010)

| Camada | Escolha |
|---|---|
| Linguagem / UI | Kotlin, Jetpack Compose, Material 3 como base com sistema de design próprio |
| Persistência | Room 3.0.x (`androidx.room3`) sobre SQLite; confirmar a versão estável no início da Fase 1 |
| Preferências | DataStore |
| Arquitetura de UI | ViewModel + `StateFlow` + estado imutável (fluxo unidirecional) |
| Injeção de dependências | Hilt |
| Datas | `java.time` |
| Segundo plano | WorkManager (backup); AlarmManager (lembretes) |
| `minSdk` | 26 (Android 8.0), a confirmar com o aparelho do usuário |

Os módulos ficam como na análise: `:app`, `:core:model` (Kotlin puro), `:core:data` e `:designsystem`.

## D-005 · Dados: identidade, tempo e exclusão ✅

- IDs em UUID.
- Todas as entidades têm `createdAt` / `updatedAt` / `deletedAt`, com exclusão lógica.
- Datas planejadas e prazos são **datas locais**; registros são **instante + fuso de origem + dia lógico gravado**.
- Recorrência é regra; nunca se materializam ocorrências futuras.
- Esquema exportado e versionado desde a v1, com testes de migração.

## D-006 · Backup e restauração ✅

- Formato: **ZIP com `manifest.json`** (versão do esquema, versão do app, data, contagens) **+ um JSON por entidade**. Nunca uma cópia crua do `.db`.
- Exportação e importação pelo seletor de arquivos do sistema (o usuário escolhe o destino).
- Restauração **substitui tudo**, depois de validação e prévia. Mesclar não está previsto.
- Auto Backup do Android ativado como rede de segurança (limite de 25 MB, só o mais recente).
- Teste obrigatório: exportar → importar → igualdade total.
- **Pronto antes do primeiro uso real.**

## D-007 · Privacidade ✅

O MVP **não declara permissão de internet**. Não há telemetria nem relatórios automáticos de falha.

## D-008 · Build e distribuição dos APKs ✅

Situação verificada na Fase 0:

- O repositório `Meraki` no GitHub é **público**. O código e a documentação ficam visíveis para qualquer pessoa; os dados pessoais nunca vão para o repositório.
- Neste ambiente de nuvem, o JDK 21 e o Gradle estão disponíveis, mas o host que distribui o Android SDK (`dl.google.com`) está **bloqueado** pela rede do ambiente. O repositório Maven do Google (`maven.google.com`) e o Maven Central estão acessíveis.

Proposta:

1. **Build local** neste ambiente para iteração rápida e testes (unitários, Robolectric, capturas de tela). Isso exige liberar `dl.google.com` na rede do ambiente, uma mudança que o usuário aprova numa tela própria.
2. **GitHub Actions** compila o APK a cada push na branch de desenvolvimento e publica versões de teste como **pre-release** no GitHub. Como o repositório é público, o APK pode ser baixado direto no celular, sem login.
3. APK de *debug* assinado com uma chave de desenvolvimento fixa, para que cada versão atualize a anterior sem desinstalar e **sem perder os dados**.

## D-009 · Direção visual 🔁 (substituída por D-011)

Três direções comparadas no quadro "Meraki — Direções visuais" (cópia das fontes em `design/fase0/`):

- **A · Caderno**: editorial, papel e tinta.
- **B · Jardim**: orgânico, formas suaves.
- **C · Ateliê**: geométrico, números grandes.

Recomendação: **A como base**, incorporando:

- a faixa de dias da semana de B;
- as barras de seções em quadrados de C;
- a linha do tempo de C, adaptada ao estilo de A.

A paleta curada de 12 cores (quatro tons cada) vale para qualquer direção.

**Aguardando escolha do usuário.**

## D-010 · Stack técnica, revisada ✅

Substitui D-004. Versões verificadas em 06/12/2026.

| Camada | Escolha |
|---|---|
| Build | Gradle 9.9, Android Gradle Plugin 9.5 (Kotlin embutido), catálogo de versões |
| Linguagem | Kotlin 2.5 |
| UI | Jetpack Compose (BOM 2026.12), Material 3 como base de comportamento, sistema de design próprio |
| Persistência | Room 3.0.x (`androidx.room3`, estável desde julho de 2026) com KSP |
| Preferências | DataStore |
| Arquitetura de UI | ViewModel + `StateFlow` + estado imutável |
| Injeção de dependências | **manual** (um `AppContainer`), não Hilt |
| `compileSdk` / `targetSdk` | `compileSdk` 37.2 (o Compose 1.13 exige 37.1 ou mais nova); `targetSdk` 37 (Android 17, o aparelho do usuário) |
| `minSdk` | **31** (Android 12) |

**Por que DI manual em vez de Hilt.** O app tem um banco, poucos repositórios e um único processo. Hilt acrescenta processamento de anotações, tempo de build e compatibilidade com mais uma ferramenta (AGP 9) sem ganho real nesse tamanho. Um contêiner explícito é mais fácil de ler e de manter com ajuda de IA. Reavaliar se o app crescer muito.

**Por que `minSdk` 31.** O aparelho do usuário é Android 17. O 31 elimina camadas de compatibilidade (tela de abertura, alarmes exatos, permissões) e ainda cobre a grande maioria dos aparelhos em uso, se o app for compartilhado no futuro.

**Identificador do app:** `io.github.gabrielvasconcelos094.meraki`, ligado ao domínio do GitHub do próprio usuário. Não pode mudar depois sem quebrar as atualizações. Pacote do código: `app.meraki`.

**Nota para publicação futura:** "Meraki" também é o nome de uma marca de produtos de rede de outra empresa. Para uso pessoal não há problema; antes de publicar numa loja, vale checar o registro de marca.

## D-011 · Direção visual: Jardim refinado 🔁 (substituída por D-015)

Substitui D-009. O usuário escolheu a direção B (Jardim) e pediu uma melhora visual significativa. Na versão refinada, as formas orgânicas carregam significado em vez de decorar:

- **Seixo**: forma orgânica única de cada projeto, sua identidade em todo o app. O traço indica o estado: cheio = ativo, tracejado = planejado, hachurado = em pausa, preenchido com ✓ = concluído.
- **Flor**: o ritmo semanal de uma prática, com uma pétala por sessão esperada. Substitui contadores e sequências.
- **Estações**: seixos semanais cujo tamanho mostra as horas dedicadas.
- Cor de projeto só em seixos, flores, barras de progresso e itens com horário. As superfícies são neutras. Sem sombras.
- Tipografia: Fraunces (suavidade 100) em títulos e reflexões; Figtree na interface.

Telas no quadro "Meraki — Direções visuais", página "Jardim refinado". *Tokens* em `docs/design.md`.

## D-012 · Assinatura dos APKs de teste ✅

Uma chave de *debug* fixa fica no repositório (`app/debug.keystore`). Ela não protege nada: serve só para que cada APK novo atualize o anterior **sem desinstalar e sem perder dados**. A versão de publicação, se houver, usará outra chave, guardada fora do repositório.

O APK distribuído pelo CI é a variante `release` **otimizada com R8** (cerca de 1,7 MB, contra 33 MB da variante de *debug*), assinada com essa mesma chave de teste. Um app Compose em modo *debug* fica visivelmente mais lento; testar a variante otimizada mostra a fluidez real. Os dois tipos de build compartilham identificador e chave, então qualquer um atualiza o outro.

## D-013 · Persistência em JSON local no MVP ✅ (por delegação)

Revê a linha "Persistência" de D-010 e o formato de D-006. O usuário pediu um app utilizável de uma vez; a forma mais rápida e segura de chegar lá foi:

- Todo o conteúdo fica num único arquivo `meraki.json` na pasta privada do app, gravado com **escrita atômica** (`AtomicFile`): ou o arquivo novo fica completo, ou o anterior continua intacto. Um arquivo ilegível é guardado à parte, nunca sobrescrito.
- O estado vive em memória (`StateFlow`) e cada mudança é gravada em segundo plano.
- **Backup = o mesmo JSON**, com cabeçalho (`format`, versão, data, contagens), exportado e importado pelo seletor de arquivos do sistema. A restauração mostra uma prévia, substitui tudo e antes guarda uma cópia do estado anterior no aparelho. Teste de ida e volta incluído.
- Por que não Room agora: para o volume de um caderno pessoal (milhares de registros, poucos MB), o arquivo único é mais simples, mais fácil de inspecionar e de migrar. Room volta à mesa se o volume crescer ou se forem necessárias consultas pesadas; a migração é ler o JSON uma vez.

## D-014 · Aba Jardim ✅ (ideia do usuário, desenho por delegação) · em parte substituída por D-016

Meraki é cuidar de algo. O Jardim mostra esse cuidado sem números nem cobrança:

- **Cada prática é uma planta.** Ela cresce com a constância (semente → broto → botão → em flor → florida) e mostra as sessões da semana como pétalas na cor plena.
- **Cada projeto é um canteiro de madeira** (antes, um seixo; ver D-015): as flores abrem conforme as atividades do projeto são concluídas; ganha musgo com os registros dos últimos 30 dias.
- **Cada atividade concluída na semana espalha flores do campo** pelo gramado (antes, tufos de grama).
- **Plantas sem cuidado descansam, nunca morrem.** Sem sessões por duas semanas (ou pausada), a planta fecha e fica acinzentada; volta a abrir quando a prática é retomada.
- Uma frase no topo resume o estado geral (florido, crescendo, brotando, descansando).

O jardim é um retrato, não um jogo: não há pontos, conquistas, perdas ou sequências quebradas.

## D-015 · Direção visual: jardim em pixel art ✅ (pedido do usuário, desenho por delegação)

Substitui D-011. O usuário achou a v0.1 "pobre e pouco criativa" e mandou como referência duas ilustrações em pixel art: um jardim de casa de campo e uma prancha de plantas em vasos. Pediu para corrigir sem propor alternativas.

- **Arte em pixels gerada por código** (`:designsystem`, `PixelCanvas`): cada planta, canteiro e cena é desenhado numa tela de baixa resolução e ampliado sem suavização. Nada de imagens fixas: a arte reflete os dados.
- **Prática = planta num vaso.** Cinco espécies (arbusto, tulipa, samambaia, suculenta, lavanda), escolhidas pelo identificador; o estágio vem da constância; as flores abertas são as sessões da semana; vaso e espécie variam.
- **Projeto = canteiro de madeira** com a plaquinha na cor do projeto, florindo com as atividades concluídas.
- **Jardim**: cena completa com céu (dia, noite no tema escuro, nublado quando o jardim descansa), árvore, cerca com portão, caminho de pedras, vasos e canteiros tocáveis com plaquinhas de nome, flores do campo, borboletas ou vaga-lumes conforme o cuidado.
- **Hoje** abre com uma faixa ilustrada: o céu acompanha a hora e as plantas do usuário ficam enfileiradas na cerca.
- **Interface**: papel creme, painéis com borda e sombra dura deslocada (sem desfoque), ícones de pixels próprios, barra de navegação de madeira. Títulos em Pixelify Sans (OFL); texto corrido continua em Figtree, para leitura confortável.

## D-016 · Semana, reposição, planta por área, foco, quadro da parede e widget ✅ (ideias do usuário e de um amigo, desenho por delegação)

O usuário trouxe uma lista de ideias com um amigo (12/2026), um print do app My Habits e a foto do quadro semanal de papel que usa. Pediu que eu separasse o que ajuda do que bagunça, melhorasse o que fosse bom e entregasse o APK. **Substitui em parte D-014 e D-015**: as plantas agora são **uma por área** e **podem adoecer e morrer**.

- **Aba Semana** (no lugar do quadro de hábitos do My Habits): cada prática mostra os 7 dias em círculos. Dias que não são da prática (dias fixos) ficam cinza e bloqueados. Toque cicla *feito → não feito → vazio*. No topo, a execução da semana em %, com a comparação por área e as últimas 6 semanas ("encontro sabático": execução, sessões, atividades, faltas e minutos de foco, com ▲▼ em relação à semana anterior).
- **Execução** = feito ÷ previsto até hoje. Hoje só conta quando já foi feito (ninguém é cobrado pelo que ainda pode fazer). Práticas "N vezes por semana" esperam o proporcional aos dias passados.
- **Falta e reposição**: marcar "não fiz" cria uma **falta** (`Miss`), que vai para a seção Reposição de Hoje e da Semana. A pessoa escolhe os **dias de reposição** em Ajustes (padrão: sábado) e pode escolher o dia de cada falta, repor agora ou descartar (feriado etc., sem efeito na planta).
- **Planta por área** (15 espécies escolhidas pelo usuário, depois 25 com a D-047: cacto, goiabeira, mangueira, roseira, begônias, girassol, margaridas, lírios, cajueiro, ipê-amarelo, ipê-rosa, flamboyant, alecrim-dourado, pé de jaca, laranjeira). Cresce com o **cuidado** (média móvel da execução da área, meia-vida de 3 semanas) e não passa da idade (ninguém vira árvore em dois dias). No auge, as de flor se cobrem de flores e as de fruto dão frutos grandes.
- **Saúde (regra justa)**: cada falta acumula *reposições perdidas* (0 a 3). A saúde da área usa a **média** entre os itens da área (práticas e projetos cujo trabalho não está nas práticas): média ≥ 0,5 (ou alguém com 2) → doente; ≥ 1,5 → muito doente; ≥ 2,5 → morta. Assim, um projeto falhando entre três só adoece a planta; tudo falhando por três reposições a mata. Planta morta pode ser **replantada** (recomeça como semente; faltas anteriores ao replantio não pesam).
- **Provocações** (desligáveis em Ajustes): ≤ 30% a partir de quarta → fantasma com a plaquinha "SHAME ON YOU"; ≥ 90% → beija-flor; 100% → chuva de flores amarelas; planta morta → sino e "SHAME! SHAME! SHAME!" uma vez por morte.
- **Diário ao concluir**: ao marcar algo feito, abre uma caixinha "O que você fez?" (pular é um toque; dá para desligar). O diário de cada projeto tem busca por palavras (sem acento) e datas.
- **Abreviações** em práticas e atividades (sugestão automática pelas iniciais; projetos deixaram de ter, D-041), usadas no widget e no quadro, para distinguir coisas da mesma área.
- **Horários**: práticas de dias fixos ou diárias podem ter horário por dia; atividades podem ter hora e duração.
- **Foco (Pomodoro)** com a planta da área na tela. O silêncio usa o modo do próprio Android ("Meraki · Foco", uma regra automática de Não Perturbe): **é nele que a pessoa escolhe os apps e pessoas que continuam avisando**, porque o Android não deixa um app escolher sozinho quais apps furam o silêncio. O tempo focado vira registro.
- **Cronograma semanal (PDF)**: A4 deitado, grade de horários como o papel do usuário, blocos coloridos com abreviação, legenda por área e o jardim no cabeçalho. *Corrigido em 0.3.2, a pedido do usuário:* é o **cronograma fixo** (o que a pessoa costuma fazer, seg a dom, nos horários das práticas), sem datas, sem feito/não feito e sem atividades avulsas; serve para qualquer semana e é só exportar de novo depois de mudar horários. Tem tela própria (prévia, práticas com dias e horários, exportar), aberta pela aba Semana e por Ajustes.
- **Marcar em três estados em todo lugar** (0.3.2): o quadradinho de práticas e atividades, em Hoje, Projeto e Semana, cicla *✓ feito → ✗ não fiz (vai para a reposição) → vazio*. A atividade marcada ✗ continua no seu dia, com o X vermelho.
- **Widget Hoje**: lista do dia nos horários, com abreviação colorida, o que não tem hora ("livre") e as reposições.

Fica de fora, por bagunçar: nada foi descartado; o que mudou de forma foi a morte das plantas (com média e replantio, em vez de punição por um item) e o silêncio por app (pelo modo do Android).

## D-017 · Registro em três estados numa folha só ✅ (pedido do usuário, desenho por delegação)

Pedido da atualização 0.4. **Substitui o ciclo de toques de D-016** (✓ → ✗ → vazio).

- Tocar no círculo de qualquer prática ou atividade (Hoje, Projeto, Semana) abre **uma folha** com os três estados lado a lado: **✓ Feito** (verde, descrição e minutos opcionais), **✗ Não feito** (vermelho, "o que impediu?" e marcadores) e **— Hoje não** (cinza, observação opcional). Trocar de estado é um toque; não há navegação entre diálogos.
- **Neutro não é falha** e respeita o ritmo: numa prática diária ou de dias fixos, o dia neutro sai do previsto; numa prática "N× por semana", não muda a meta da semana (ela ainda pode ser cumprida em outro dia); numa atividade com data, o dia neutro não vira falta.
- Não se marca ✓ ou ✗ de prática num dia futuro; atividade pode ser concluída antes do dia.
- Gravado como: ✓ = `Entry`; ✗ = `Miss` (com `note`, `tagIds`); — = `Skip` (novo). Trocar de estado remove o registro anterior do mesmo dia, sem duplicar.

## D-018 · Encerramento automático do dia ✅ (pedido do usuário) · regras finas 🟡 (proposta)

- Ao virar o dia, o que estava previsto e ficou **sem registro** vira **não feito** (`Miss.auto = true`), e entra na reposição. Registros manuais (feito, não feito, neutro) **nunca** são trocados.
- Roda ao abrir o app, ao voltar a ele, na virada do dia com o app aberto, quando o widget atualiza (alarme na virada do dia, mudança de hora e de fuso). É idempotente (`MerakiData.closedThrough`): pode rodar quantas vezes for, sem duplicar; dias fechados com o app fechado são fechados na próxima abertura.
- 🟡 **Práticas "N× por semana"** não falham por dia: só no domingo se conta o que faltou para a meta (proporcional aos dias ativos), descontando faltas já marcadas; essas faltas ficam datadas no domingo.
- 🟡 **Primeira execução não cobra o passado**: quem atualiza da 0.3 começa com o encerramento a partir de ontem, sem uma enxurrada de faltas antigas.
- 🟡 **Projetos dormentes não cobram**: práticas e atividades de projetos pausados, concluídos ou arquivados (e práticas pausadas) ficam fora da semana, da planta e do encerramento. Excluir uma atividade ou projeto leva junto as faltas abertas dele.

## D-019 · Virada do dia à meia-noite, ajustável 🟡 (proposta; substitui o padrão de D-005)

O "dia lógico" de D-005 virava às 4 h, o que fazia o app parecer parado depois da meia-noite. Novo padrão: **meia-noite**, com opção em Ajustes (meia-noite, 2 h, 4 h ou 6 h) para quem dorme tarde. Com o app aberto, um relógio interno acompanha a data; o widget agenda um alarme para a virada.

## D-020 · Marcadores de obstáculo ✅ (pedido do usuário)

Texto livre + **marcadores** (`Tag`) reutilizáveis num "não feito": escolher os existentes ou criar um novo ali mesmo (sem diferenciar maiúsculas). Ajustes lista os marcadores com a contagem de registros; renomear e apagar (apagar tira o marcador dos registros, não os registros). A estrutura já permite estatísticas: obstáculos mais frequentes num período e áreas afetadas (`Obstacles`). A tela de estatísticas fica para depois.

## D-021 · Meta do projeto, separada da frequência ✅ (pedido do usuário) · forma 🟡 (proposta)

- Frequência é o **ritmo** de uma prática (já existia); **meta** é o que o projeto quer alcançar.
- 🟡 Uma meta por projeto, de três tipos, sem forçar números: **Desenvolver** (qualitativa: "escrever com segurança"), **Entregar** (concreta: "defender a dissertação") e **Medir** (quantitativa: alvo, unidade, andamento com + e −). O prazo da meta é o prazo do projeto (`targetDate`). "Marcar como alcançada" guarda a data.
- Textos de ajuda em cada seção e a folha "Como o Meraki se organiza" explicam área, projeto, meta, prática, atividade e registro. Nada foi renomeado no modelo.

## D-022 · Estilos visuais: orgânico como padrão, pixel preservado ✅ (pedido do usuário, desenho por delegação) · padrão muda na D-058

**Substitui D-015 como padrão; D-015 continua valendo como o estilo "Pixel art".**

- Ajustes → Aparência: **Orgânico** (padrão), **Pixel art** (o visual de 0.2–0.3, intacto) e **Jardim ilustrado** (disponível desde a 0.8.3, D-042). O estilo muda só a aparência; os dados são os mesmos.
- **Orgânico (minimalista escandinavo)**, a partir da logo (folha que vira ✓, círculo dourado aberto, estrela de quatro pontas): papel marfim, oliva da logo como cor de marca, terracota como acento, dourado nos detalhes; paleta dos projetos em tons pastéis naturais (sálvia, manteiga, terracota, rosa suave…), com contraste AA nos textos pequenos. Títulos em **Fraunces** suave (OFL), texto em Figtree. Cartões de cantos macios com borda fina e sombra difusa; botões em cápsula; ícones de traço fino redesenhados; barra de navegação clara flutuante; divisórias e barras de progresso contínuas.
- **Plantas ilustradas em vetor** (`PlantPainter`): as 15 espécies com silhueta própria, volume em camadas, luz do alto à esquerda, flores e frutos com brilho; mesmos estágios e estados de saúde. Jardim, faixa do Hoje, canteiros dos projetos, bichos (beija-flor, fantasma, chuva de flores, sino) e o PDF também ganharam versão vetorial. O widget acompanha o estilo.
- **Ícone do app** feito com a logo enviada pelo usuário, sem alterá-la (camada adaptativa sobre o creme da própria logo, e camada monocromática para ícones temáticos).

## D-023 · Percentuais em três partes: feito, perdido, em aberto 🟡 (proposta) · substituída por D-028

- Cada compromisso da semana (prática ou atividade com data na semana) **pesa igual** no plano.
- "Em aberto" (ainda alcançável) nunca é cobrado; "perdido" só quando já não cabe na semana.
- Práticas "N× por semana" esperam ⌊N × dias ativos / 7⌋; dias neutros tiram o dia dos disponíveis, não a meta.
- Atividades sem data concluídas aparecem como **extras**, fora do percentual. Sem nada previsto, nenhum número.
- Constância usa o mesmo cálculo semana a semana. Detalhes em `docs/auditoria-0.5.md`.

## D-024 · Estado "com sede" no jardim 🟡 (proposta)

Entre saudável e doente: a área perdeu algo nesta semana, ou ao menos 25 % dos itens têm falta recente em aberto. Folhas caídas e desbotadas no estilo orgânico (o pixel não muda). Limiares de doença inalterados.

## D-025 · Metas por período ✅ (pedido do usuário) · regras 🟡 (proposta)

- Várias metas por projeto, separadas da frequência; alcançar uma meta não conclui o projeto.
- 🟡 Período semana (termina no domingo), mês (último dia) ou datas escolhidas. Semana e mês encerrados sem alcançar → **não alcançada**; datas escolhidas → **atrasada** até ser alcançada ou encerrada.
- 🟡 Migração: a meta única antiga vira uma meta de datas escolhidas (início do projeto → prazo). Esquema 4.

## D-026 · Uma regra de cor e paleta ampliada 🟡 (proposta)

Prática e atividade usam a cor do projeto; sem projeto, a cor própria da prática; senão neutro (`colorKeyOf`), no quadro, no PDF, no widget e nas listas. Paleta de 12 para 19 cores (carmim, coral, ouro, folha, petróleo, índigo, ameixa), nos dois estilos. Cores já escolhidas não mudam; novas áreas e práticas sugerem uma cor ainda não usada.

## D-027 · Compartilhar o jardim como imagem 🟡 (proposta)

PNG de 1440 px desenhado fora da tela (sem barras nem botões), com nomes das plantas, data e "Meraki", enviado pela folha de compartilhamento do Android via `FileProvider` (pasta de cache). Nenhuma permissão nova.

## D-028 · Percentual até a data de corte, por ocorrências ✅ (aprovada pelo usuário, v0.6)

Análise em `docs/analise-0.6.md`. Substitui D-023 e retoma o "previsto até hoje" de D-016.

- Percentual = Σ feito ÷ Σ devido até a data de corte (hoje, ou o fim de uma semana já encerrada). Hoje conta inteiro; o futuro não entra e aparece à parte ("mais 5 até dom").
- Cada sessão de prática e cada atividade com data vale uma ocorrência: uma prática diária pesa mais que uma atividade única.
- Feito antes da hora entra no feito e no devido. Sem nada devido, sem número.
- A mesma soma vale para semana, área e projeto (nunca média de percentuais).
- Comemorações do jardim e constância olham a semana inteira (feito ÷ previsto).

## D-029 · Práticas "N× por semana" nunca são cobradas antes da hora ✅ (aprovada com esclarecimento do usuário)

- Várias sessões no mesmo dia valem (as três no último dia, se for preciso); "+ uma sessão" no registro do dia.
- Até a véspera do último dia da semana, devido = feito (o feito conta, nada é cobrado); no último dia, a meta inteira passa a ser devida.
- Só se perde quando a semana acaba; o jardim também não fica com sede antes disso.
- Não se confundem com reposições: não geram card de reposição (D-033).

## D-030 · Primeiro dia da semana configurável ✅ (aprovada)

Segunda ou domingo, em Ajustes. Vale na hora para tudo: Semana, faixa do Hoje, metas da semana, reposição, jardim, constância, diário, cronograma e PDF. Reposições já encerradas não reabrem; as estatísticas passadas se reagrupam.

## D-031 · Reposição dentro da semana ✅ (aprovada) · substitui a reposição de D-016

- A falta vai sozinha para o próximo dia de reposição da mesma semana; sem nenhum, para o último dia; falta no último dia só pode ser reposta nele.
- Dá para escolher outro dia, de hoje até o fim da semana, e um horário opcional.
- No fim da semana, o que não foi reposto se encerra como **não reposto** (`expiredOn`), mesmo com o app fechado (o encerramento roda ao abrir e na virada do dia). Não passa para a semana seguinte e nunca reabre.
- Sem "Descartar".

## D-032 · Semana encerrada fica como ficou ✅ (aprovada)

Dias de semanas encerradas não se remarcam. Exceção: uma atividade atrasada ainda pode ser feita, e conta no dia em que foi feita.

## D-033 · "N× por semana" sem reposição ✅ (aprovada)

O que faltou para a meta no fim da semana vira "não realizado", já encerrado, datado no último dia da semana.

## D-034 · Saúde da planta por semanas ✅ (aprovada)

Cada coisa da área (prática ou projeto) tem uma dívida de 0 a 3: +1 por semana encerrada sem cumprir o previsto, −1 por semana cumprida, sem mudança em semana sem nada previsto. Conta desde a primeira semana inteira depois do plantio. A média da área dá doente (≥ 0,5 ou alguma ≥ 2), muito doente (≥ 1,5) e morta (≥ 2,5). Com sede: na semana corrente, uma falta esperando reposição ou algo já perdido. A planta se recupera aos poucos com semanas bem cuidadas.

## D-035 · Percentual semanal do projeto ✅ (aprovada)

Uma linha na tela do projeto ("Esta semana: 50% até hoje (1 de 2)"), separada do "x de y atividades".

## D-036 · A planta do projeto é a da área ✅ (aprovada)

O canteiro de madeira dos projetos era da época em que cada projeto era um canteiro (D-014). Desde D-034 quem cresce é a planta da **área**. Por isso o cartão e o cabeçalho do projeto passam a mostrar a **espécie da área do projeto**, igual à do Jardim (mesmo estágio e mesma saúde). Projeto só planejado aparece como broto; projeto concluído, no auge. Projeto sem área mostra o vaso com a muda. A cor do projeto continua no cartão, nas barras e nos rótulos. O andamento das atividades segue na barra de progresso: a planta não mostra um segundo número.
A associação é fixa e não é configurável pelo usuário: a planta do projeto é sempre a da sua área (a espécie da área se troca na própria área, no Jardim). Alternativa descartada: cada projeto crescer a própria planta (dois critérios de crescimento para a mesma espécie confundiriam o Jardim).

## D-037 · Balanço: análises do período ✅ (aprovada)

A aba Balanço ganha quatro leituras: **Resumo** (a revisão da semana, como antes), **Marcadores**, **Por item** e **Horários**, com período (4, 12 ou 26 semanas) e, quando faz sentido, área. Tudo é calculado dos registros por `Insights` (`:core:model`), sem gravar nada novo além do histórico de horários (D-038).
- **Só o que está decidido entra.** Contam dias até ontem. Uma falta de semana ainda aberta, que pode ser reposta, só entra quando a semana fecha. Dia neutro sai (mesma regra do `Progress`); a soma de feito e devido de uma semana fechada é igual à da aba Semana (há teste de reconciliação).
- **"Parcialmente realizada"** não existe no modelo, então é lido de dois fatos: *reposta depois* (sessão com `makeUpFor`) e, nas práticas N× por semana, a semana que ficou abaixo da meta (visível na série semanal). A taxa de realização conta feito e reposto; o "no próprio dia" aparece à parte.
- **Marcadores só existem nas faltas.** Por isso não há "taxa de realização por marcador" (seria 0 por construção). Cada marcador mostra: faltas, itens atingidos, parte das faltas com marcador e **taxa de reposição** (repostas ÷ decididas). Faltas sem marcador (à mão) e sem registro (automáticas) aparecem separadas, para a lista não parecer negligência do usuário. Uma falta pode ter vários marcadores: as partes somam mais de 100%.
- **Estatística:** toda taxa aparece com n; intervalo de Wilson de 95%; abaixo de 8 ocorrências a linha fica em cinza, sem ranking por taxa e sem conclusão. O ranking de marcadores é por contagem.
- **"Atividade ou ação"** lido como projeto ou prática; uma atividade avulsa tem uma só ocorrência e entra pelo projeto.
- **Linguagem:** os números descrevem associação ("coincidiu"), nunca causa.

## D-038 · Histórico de horários ✅ (aprovada)

Antes só valia o horário atual: salvar uma prática sobrescrevia `slots`. Agora cada mudança de horário fixo acrescenta um `ScheduleRecord` (prática, a partir de que dia, horários). Só se acrescenta; mudar o nome não gera registro; várias mudanças no mesmo dia viram uma. A migração 4 → 5 (também na restauração de backup) cria **um** primeiro registro por prática, datado do dia da migração. **Antes disso o horário é desconhecido** e não entra nas análises de horário (a tela diz quantas ocorrências ficaram de fora); preencher o passado com o horário atual seria inventar. O horário de uma atividade avulsa é o último planejado (`startMinute`): ela ocorre uma vez. O registro guarda também o **ritmo** vigente (dias e frequência), ainda sem uso nas contas: mudanças de ritmo continuam reescrevendo o passado nas porcentagens (`Progress`), e guardá-las agora permite corrigir isso depois sem perder nada. Limitação conhecida: projetos concluídos, pausados ou arquivados, e práticas pausadas, saem das contas semanais (`isActive` olha o estado de hoje) e por isso somem de Por item e Horários; a correção sugerida (contar pelo estado da época) fica como proposta futura. Não se usa a hora do registro (`Entry.at`): ela diz quando se marcou, não quando se fez.

## D-039 · Horário fixo × sem horário ✅ (aprovada)

Compara-se a taxa de realização das ocorrências com e sem horário fixo no dia, só onde o horário é conhecido. Como práticas diferentes diferem em muito mais do que o horário, a comparação mais honesta é a **mesma prática antes e depois** de mudar; ela vem logo abaixo, junto das faixas do dia. Práticas "N× por semana" ficam de fora (não têm dia devido, D-029) e a tela diz quantas.

## D-040 · Gráficos do Balanço ✅ (aprovada)

Barras semanais de feito ÷ devido (a semana em curso em tom claro, porque não fechou) com uma linha tracejada na semana em que o horário mudou; barras de faltas por semana. Desenhados com os mesmos componentes e cores do app (cantos macios, `brand`; cinza para pouca amostra).

## D-041 · Projetos não têm abreviação ✅ (aprovada, pedido do usuário)

Abreviação é para práticas e atividades, que são o que o cronograma, o quadro e o widget mostram. Projetos usam sempre o nome completo: sem campo no formulário, sem sugestão automática, sem " · SIGLA" nos cartões e no cabeçalho. O funcionamento das abreviações de práticas (campo, sugestão pelas iniciais) e de atividades (sugestão pelo título) não mudou. **Migração 5 → 6:** a abreviação que um projeto já tinha passa para as práticas e atividades dele que não tinham uma própria, para que nada mude no cronograma, no quadro e no widget de quem já usava; depois o campo do projeto é esvaziado (fica no modelo só para a migração ler). Atividades ganharam o campo `abbr` (sem tela de edição, como antes: vazio = sugerida pelo título).

## Princípio · dados pessoais são do usuário ✅ (aprovado pelo usuário)

O Meraki não traz nem cadastra projetos, práticas, atividades ou registros do usuário (por exemplo, o projeto pessoal "Etapa 0"). Isso vale para o código, os dados de exemplo e as migrações. Os dados de exemplo dos testes e das capturas são fictícios e ficam só em `src/test`. Quem cria e configura projetos e práticas é o usuário.

## D-042 · Estilo "Jardim ilustrado" ✅ (pedido do usuário) · desenho 🟡 (proposta)

Terceira opção em Ajustes → Aparência, reservada em D-022. É um **jardim tropical pintado à guache**, quente e vivo, sobre a mesma estrutura do Orgânico (mesmas telas, dados e ícones de traço). A 0.8.3 trouxe a base; a 0.8.4 trocou as cores verde-névoa pelas tropicais e deu plantas próprias:
- **Cores:** papel cor de manga madura, tinta de ameixa-escura, esmeralda de folha de bananeira como marca, hibisco como acento e manga na navegação ativa; versão escura em ameixa-noite. Paleta de projetos própria (Papaia, Bananeira, Orquídea, Hibisco, Lagoa, Manga, Telha, Caribe, Maracujá, Coco, Palmeira, Jenipapo, Açaí…), com as mesmas chaves e ordem das outras.
- **Forma:** painéis e botões com contorno de tinta e uma sombra recortada logo abaixo; cantos mais redondos. Títulos maiores e mais firmes (mesmas fontes).
- **Plantas (`PlantPainter`, modo tropical):** verdes esmeralda e limão, troncos avermelhados; folhas com contorno de tinta; folhas largas de bananeira nos pés de todas as plantas (as da copa foram retiradas na 0.8.5: pareciam soltas); helicônia (brácteas vermelhas com borda dourada) e um hibisco pink nos pés das plantas adultas saudáveis; contorno de tinta também nos troncos e no cacto; alecrim-dourado em amarelo luminoso e begônia mais clara, com mais flores; flores de hibisco com coluna de estames. Flores e frutos mais quentes: ipê-amarelo dourado-alaranjado, ipê-rosa magenta, flamboyant vermelho-fogo, rosas coral, girassol alaranjado, margarida em gérbera rosa, lírio tigrado e flor de cacto pink. As regras de estágio e saúde são as mesmas.
- **Cena do jardim:** muro cor de pêssego, gramado esmeralda, céu de fim de tarde, raios de sol e mais flores no primeiro plano.
- PDF e widget seguem a paleta do estilo escolhido; as plantas do PDF também usam o modo tropical. A escolha só muda a aparência; fica gravada nas configurações e no backup.
O desenho segue 🟡 até o usuário aprovar ou pedir ajustes.

## D-043 · Plantas do estilo Pixel mais limpas ✅ (pedido do usuário)

A folhagem das árvores deixou de usar pontos claros e escuros ao acaso (que viravam ruído quando ampliados) e passou a usar **tufos**: pequenos carimbos de claro em cima e escuro embaixo, numa grade deslocada, que se leem como monte de folhas. As folhas do girassol agora são apontadas, com nervura central, e deixam de parecer bambu. Nada muda nas espécies, estágios, estados de saúde, flores e frutos. Imagens guardadas continuam as mesmas; só o desenho é novo.

## D-044 · Ambiente sonoro do foco: gravações do usuário em laço 🟡 (proposta)

**Problema.** O temporizador não tem som. O pedido é uma biblioteca de ambientes, com mistura, volume, combinações favoritas e a opção de não usar áudio, sem internet e sem custo recorrente.
**Histórico.** A 0.9.0 sintetizava todos os sons no aparelho. O usuário avaliou e rejeitou todos, exceto os pássaros, e enviou 12 loops gravados (13,2 s, feitos para repetir sem emenda). A 0.9.1 trocou o catálogo (WAV). A 0.9.2 passou a usar os mesmos 12 em **OGG Vorbis** (mono, 48 kHz, ~150 KB cada, enviados pelo usuário) e corrigiu o nivelamento.
**Catálogo da 0.9.1.** *Natureza*: chuva, floresta, pássaros, vento, rio, oceano, vento do deserto. *Aconchego*: fogueira, chuva no telhado, noite. *Lugares*: cidade à noite, caverna, masmorra. Só os pássaros continuam sintetizados (em tempo real, `Synth`); os outros 12 são arquivos em `app/src/main/res/raw/amb_*.ogg`.
**Como toca.** `AmbienceSamples` decodifica o OGG uma vez (`MediaExtractor` + `MediaCodec`, resample linear se a taxa não for 48 kHz). `SampleLoop.prepare` (1) tira o infrassom (< 30 Hz), (2) mede o nível só da parte audível (> 150 Hz), (3) ajusta o ganho (até 4×) limitado pelo pico (a chuva tem gotas ~18× mais fortes que a média; a 0.9.1 as levava a mais de 2 e estourava), (4) aplica um limitador suave em 0,9 e (5) emenda o fim no começo com 50 ms de fusão. Cada camada começa num ponto aleatório do loop. Arquivo ausente ou que não decodifica vira silêncio, sem travar o foco.
**Custo.** Os 12 arquivos OGG somam ≈1,7 MB (na 0.9.1, em WAV, eram ≈15 MB). A decodificação por `MediaCodec` não roda nos testes (Robolectric) e **precisa ser conferida num aparelho**.
**Sons com pouco som audível.** Masmorra e vento do deserto têm quase toda a energia abaixo de 80 Hz (retumbar): ficam fracos em alto-falante de celular e melhores em fones.
**Licença.** Os arquivos foram fornecidos pelo usuário, que é responsável por ter o direito de publicá-los neste repositório público. Origem e condições ficam em `docs/sons.md`.
**Chuva (0.9.3).** O usuário achou que nenhum dos dois sons de chuva do pacote parecia chuva; foram trocados por gravações CC0 do OpenGameArt (origem em `docs/sons.md`).
**Resposta dos botões (0.9.3).** Decodificar e preparar um laço leva centenas de ms e antes acontecia na tela, com a trava do áudio presa: o toque travava e o som falhava. Agora um `LoopCache` (laços prontos, no máximo 8) é preenchido por uma linha de execução própria (também com antecedência, para os sons do grupo à vista); o mixer nunca carrega sob a trava do áudio; trocas e prévias usam rampas de 0,3 s (sessão: 2 s na entrada); a prévia não usa serviço em primeiro plano (só a sessão de foco); o `AudioTrack` usa buffer curto (50 ms por bloco).
**Interface e catálogo (0.9.4).** O painel de sons virou uma folha atrás do botão "Configurar ambiente sonoro", para o "Começar" ficar à vista. Novo grupo "Animais" (pássaros, lobos, corujas, corvos, grilos) e "Trovões e raios" em Natureza, todos de domínio público/CC0 (`docs/sons.md`). O aquecimento de laços e a aplicação da escolha do usuário usam filas separadas (o aquecimento atrasava a troca de som).
**Catálogo da 0.9.5 (substitui todos os anteriores).** O usuário disse que os sons ainda estavam ruins e enviou 60 gravações que baixou ("domínio público"); o catálogo anterior inteiro saiu, inclusive os pássaros sintetizados (o sintetizador foi removido). Oito grupos: Chuva (8, com trovões), Água (6), Vento e campo (8), Animais (12), Ruídos (4, com batimento cardíaco), Cidade e viagem (8), Casa (6), Música e meditação (8). Os originais tinham fade-in/out de 1–3 s e a maioria não fechava laço; foram tratados um a um (corte das pontas, fusão de 2 s gravada no arquivo, períodos inteiros nos rítmicos; `docs/sons.md`). OGG mono 32 kHz ≈ 6,3 MB. O nivelamento passou a medir o nível total e o acima de 150 Hz em média (sons graves não ficam enormes) e a aceitar até 24× de ganho (gravações muito baixas); o `LoopCache` ganhou orçamento de memória (10 milhões de amostras, 40 MB) em vez de contagem. A folha de sons quebra linha (antes rolava na horizontal) e aquece só 4 sons do grupo à vista. **Pendente:** o usuário confirmar o direito de distribuir os arquivos (o pacote parece vir de um aplicativo; origem não verificada) e ouvir no aparelho.
**Fora desta versão (0.9.1–0.9.4).** Café, biblioteca, música clássica, ruídos (branco, rosa, marrom) e música gerada: os sons sintetizados correspondentes foram removidos; voltam se houver gravações.
**Uso.** Padrão: **um som por vez**; tocar num som já o toca (prévia) e troca o anterior; tocar no que está ligado desliga. A chave "Misturar vários sons" libera até 8 camadas ao mesmo tempo, cada uma com volume próprio, mais um volume geral; combinações favoritas com nome; "Sem som" é o padrão. O som só toca com uma sessão de foco em andamento (e na prévia). Pausa e fim de sessão baixam o som em ~1,5 s; a pausa curta entre focos fica sem som, a menos que o usuário peça.
**Dados.** `Settings` ganha `soundMix`, `soundMaster`, `soundFavorites` e `soundOnBreak`, todos com padrão vazio; entram no backup sem mudar o esquema. Chaves de sons antigos (piano, ruído branco, lareira…) são ignoradas ao ler, inclusive nos favoritos.

## D-045 · Som com a tela apagada: serviço em primeiro plano de mídia 🟡 (proposta)

Para o som continuar com a tela apagada, o app usa um serviço em primeiro plano do tipo `mediaPlayback` (permissões `FOREGROUND_SERVICE` e `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, ambas comuns, sem pedido ao usuário e **sem internet**).
- Só é iniciado por um toque do usuário com o app aberto (iniciar foco ou tocar a prévia).
- Reaproveita a notificação do foco (cronômetro) com a ação "Parar som"; não cria uma segunda.
- Pede foco de áudio (mídia) e pausa se outro app tomar o som ou se os fones forem desligados.
- Todo fim de estado do `Focus` (pausa, retomada, parar, concluir, inclusive pelo alarme com o app fechado) avisa o serviço; ele também se encerra sozinho na hora do fim como garantia.
- O modo "Meraki · Foco" (Não perturbe) passa a permitir **mídia** na política, para o silêncio de notificações não calar o próprio ambiente sonoro.

## D-046 · Cuidado visual da planta durante o foco: cenas simbólicas 🟡 (proposta)

Ao iniciar o foco numa atividade, a tela mostra **a planta real da área daquela atividade** (mesma espécie, estágio e saúde do Jardim, nada inventado) e uma sequência de cuidados: luz do sol, rega, mexer a terra, cuidar das folhas e, no fim, uma brisa de brilho. A sessão se divide em atos pela fração decorrida do tempo.
- **Simbólico:** os cuidados são objetos e partículas que passam por cima da planta (regador, gotas, pá, tesoura, luz). A planta desenhada é sempre `plant.look()`, nunca maior, mais saudável ou mais viçosa por causa da sessão. Concluir uma sessão não muda o Jardim além do que o registro de foco já fazia.
- **Honestidade com a saúde:** planta com sede começa pela rega; doente, pelas folhas; **morta** só recebe luz e brisa (regar uma planta morta sugeriria ressurreição). Atividade sem área mostra uma muda de terra vazia e a frase "esta atividade ainda não tem planta no jardim", em vez da margarida genérica de antes.
- **Três linguagens, sem misturar:** Orgânico (vetores suaves, traço fino, paleta névoa), Pixel (sprites em `PixelCanvas`, quadros em passos de 6–8 por segundo) e Jardim ilustrado (contorno de tinta, cores tropicais, beija-flor).
- **Desempenho e bateria:** a planta fica numa camada estática; só a camada de cuidados é redesenhada (≈20 quadros/s no vetor), e só com a tela acesa e o app visível (parada no `onStop`). Movimento reduzido (escala de animação do sistema = 0) mostra um quadro parado de cada ato.
- **Legibilidade:** o cronômetro continua sendo o maior elemento; a cena fica acima dele, não por trás.
- **Acessibilidade:** a descrição da cena muda a cada ato (não a cada quadro); o tempo restante é anunciado por minuto.

## D-047 · Mais plantas no jardim: 25 espécies 🟡 (proposta)

A pedido do usuário ("escolha por mim"), o catálogo passa de 15 para 25 espécies, todas nos três estilos: salgueiro, carvalho, cerejeira, coqueiro, palmeira-real, tulipas, lavanda, hortênsias, papoulas e orquídeas (goiabeira já existia).
- **Escolha:** árvores pedidas pelo usuário (palmeiras em duas: com frutos e com flores) e cinco flores de silhuetas distintas, para não se confundirem em tamanho pequeno. Hibisco ficou de fora: já aparece como enfeite do Jardim ilustrado.
- **Compatibilidade:** as novas ficam no fim da lista; quem nunca escolheu planta mantém o sorteio entre as 15 originais.
- **Frutos × flores:** carvalho (bolotas) e coqueiro (cocos) dão fruto no auge; as demais florescem.

## D-048 · O passado não muda quando um item se encerra 🟡 (proposta)

Pedido do usuário: projetos arquivados precisam continuar disponíveis para as estatísticas de longo prazo.
- **Problema achado:** pausar, concluir ou arquivar um projeto (ou pausar uma prática) tirava todas as semanas passadas dele das contas, porque "em andamento" valia pelo estado de hoje. Reativar fazia o inverso: o tempo parado virava dias perdidos.
- **Decisão proposta:** cada projeto e cada prática guarda os **períodos** em que esteve parado (`dormantSpans`, `pausedSpans`). Cada dia é julgado pelo estado daquele dia: depois de encerrado nada é cobrado, antes dele tudo continua contando. Arquivar continua não apagando nada; excluir continua sendo a única forma de tirar um projeto das contas.
- **"N× por semana":** semana em que o item parou no meio conta só o que foi feito, sem cobrar a meta que ficou pela metade.
- **Migração 7 → 8:** itens já parados ganham um período aberto a partir do **dia seguinte à última atividade** deles (sessões, atividades feitas, faltas), nunca depois da última alteração; sem atividade, desde a criação. Datar pela última alteração inventaria meses de faltas num projeto arquivado e depois renomeado (fuso UTC, margem de um dia). Sem período registrado, vale o estado de hoje, como antes.
- **Interface:** o Balanço lista também os arquivados (por último) e mostra as semanas deles com um aviso de que estão encerrados.

## D-049 · Volume de cada som é independente 🟡 (proposta)

- O limitador do mixer passa a reduzir o conjunto conforme o **número de vozes audíveis** (a partir de duas), e não pela potência dos volumes: mexer no volume de um som não altera o dos outros, e baixar um som nunca faz o conjunto subir.
- Cada som lembra o último volume (`soundVolumes`, vai no backup): ao sair e voltar à mistura, volta como estava. O volume geral continua separado.
- Efeito colateral aceito: misturas de poucos sons em volume médio ficam um pouco diferentes de antes (sem queda automática de ganho).

## D-050 · Estatísticas de horário por intervalo exato 🟡 (proposta)

- Cada ocorrência leva o intervalo planejado (início e duração) que estava em vigor **naquele dia**; o Balanço agrupa pelo intervalo exato, sem faixas (9–10, 10–11 e 10–12 são grupos distintos; quem volta a um horário antigo se junta ao grupo dele). Sobreposição não é somada: cada intervalo é um grupo, e a UI avisa que atividades diferentes misturam o efeito de cada uma.
- "Melhor horário" só aparece entre grupos com amostra suficiente (≥ 8) e só como "seguro" se o intervalo de Wilson não se toca com o dos outros (`Rate.low`, `Stats.clearlyDifferent`).
- Passado imutável: práticas usam `ScheduleRecord` (só se acrescenta); atividades congelam o horário ao serem feitas ou falharem. Edição de horário no dia já decidido vale a partir de amanhã.
- Limites: a hora em que o usuário toca para marcar (`Entry.at`) não é a hora em que a sessão aconteceu, então não entra nas estatísticas; o horário "efetivo" é o planejado em vigor. Atividades antigas, sem foto do horário, usam o horário atual.

## D-051 · Identidade visual das árvores 🟡 (proposta)

Salgueiro (cortina pendente), carvalho (copa larga de lóbulos, raízes), cerejeira (andares achatados, casca avermelhada, pétalas) e ipê (copa alta e estreita, flores em trompeta) com silhuetas distintas nos três estilos.

## D-052 · Trocar de projeto mantém a planta; área parada adoece 🟡 (proposta)

- **Já era assim (conferido por teste, `AreaSwapTest`):** pausar, concluir ou arquivar um projeto tira dele (e das práticas dele) a cobrança, e a dívida dele sai da conta da planta. Começar outro projeto na mesma área passa a contar só dali em diante. Pausar "English File" e criar "Reading" no lugar mantém a planta da área viva e saudável; sem a troca, a mesma planta morreria.
- **Lacuna corrigida:** uma área em que **nada** estava em andamento ficava "saudável" para sempre, com o cuidado congelado. Agora, uma semana inteira em que a área tinha algo seu (projeto ou prática), nenhum dia teve algo em andamento e não houve registro nela conta como **semana parada**: soma 1 à dívida de parada; cada semana com algo em andamento desconta 1. Mesma escala da D-034: 1, 2 e 3 semanas paradas dão doente, muito doente e morta. A planta mostra o pior entre a saúde das coisas da área e a saúde por parada; o cuidado acumulado (e com ele o estágio) desce, com a semana parada valendo zero.
- A lista do Jardim diz o motivo: "Doente · nada em andamento na área".
- Área sem nenhum projeto ou prática (recém-criada) continua saudável: só adoece quem já teve algo.
- **Para decidir:** pausar tudo por uma semana de férias deixa a planta doente por uma semana. Alternativa: dar uma semana de carência antes de contar a primeira semana parada.

## D-053 · Pousio: períodos de exceção 🟡 (proposta) · regras e limites substituídos pela D-055

Nome proposto: **Pousio**, o descanso da terra para voltar a dar. Alternativas: Estufa, Abrigo.

- **O que é.** Um período de 1 a 7 dias, com início (hoje ou até 14 dias à frente, nunca no passado) e fim visíveis. Cada prática pode ficar **em repouso** (padrão), em **rega mínima** ou **como sempre**; cada projeto pode ter as atividades em repouso ou não. Atividades sem projeto ficam sempre em repouso. A escolha fica salva para a próxima vez e é copiada para o período na ativação: mudar o padrão não altera um período em curso.
- **Repouso.** Nada é cobrado: não nasce falta, não há reposição, a semana conta só os dias de fora (a meta "N× por semana" é proporcional a eles). A planta não piora por isso: semana totalmente protegida não soma nem desconta dívida, e não conta como área parada (D-052). Sessão feita assim mesmo entra no diário.
- **Rega mínima** (só práticas). Em vez do ritmo normal, um número pequeno de sessões (1 a 3) no período inteiro, em qualquer dia. Sessão curta conta (o app conta vezes, não minutos). Cumprir conta como cuidado; não cumprir conta como qualquer falta, uma única vez, no fim do período, sem reposição.
- **Limites.** No máximo **7 dias protegidos, em até 2 períodos, em qualquer janela de 28 dias**, um por vez. Sem o limite de períodos, um dia solto toda semana livraria para sempre uma prática semanal. A meta "N× por semana" reduzida é arredondada (1× só é dispensada com 4 dias ou mais de pousio na semana). O pousio não esconde área que a pessoa já deixou parada: a conta de área parada (D-052) olha o que ela mesma pausou ou encerrou. Encerrar antes vale a partir de amanhã e devolve os dias não usados; na rega mínima, o que foi feito conta e nada é cobrado. Período que ainda não começou pode ser cancelado.
- **Passado imutável.** Os períodos são guardados (`respites`) e nunca reescritos; o que era falta antes de ativar continua sendo.
- **Durante o pousio** não há fantasma nem vergonha; semana com pousio também não tem chuva de flor nem beija-flor (o plano encolheu).
- **Criado durante o período:** práticas e projetos novos seguem como sempre; atividades avulsas descansam junto.
- **Encerrar no mesmo dia** ainda gasta 1 dia do limite (hoje fica protegido).
- **Para decidir:** o nome; o limite (7 a cada 28); se a rega mínima não cumprida deve ser neutra em vez de cobrar; o padrão "repousar tudo".

## D-054 · Tolerância do jardim 🟡 (proposta; altera um ponto da D-034 ✅)

- **Um único ajuste:** quantas semanas seguidas sem cuidado até uma planta morrer: **3 (Atento, padrão, como na D-034), 4 (Gentil) ou 5 (Paciente)**. Não há opção mais dura nem mais frouxa.
- **Fixo:** o primeiro sinal de doença continua na primeira semana perdida; a sede continua igual; cada semana bem cuidada recupera o mesmo de sempre (um terço da escala); semana sem nada previsto não mexe; o estágio de crescimento e a constância não mudam.
- **Como funciona:** cada semana perdida soma 1/N da escala (antes, sempre 1/3). Os limiares são fixos (doente, muito doente, morta). A mudança vale **a partir da semana seguinte** e cada semana passada continua contada pela tolerância da época: nenhuma planta muda de saúde no momento do ajuste, e voltar ao padrão também não mata nada de imediato.
- **Alternativas descartadas:** editar limiares ou percentuais (complexo e fácil de anular a mecânica); contar "semana cuidada" com 70% feito (muda o sentido de "feito"; pode entrar depois se o usuário quiser).

## D-055 · Pousio de uma ou duas semanas, com tudo opcional 🟡 (pedido do usuário; detalhes propostos)

Pedido: uma semana, uma vez por mês; duas semanas seguidas, uma vez por ano; nada obrigatório, tudo visível, nenhuma planta adoece. (O documento escreve "Pausio"; o app mantém **Pousio**.)

- **Só duas durações:** 7 ou 14 dias, começando hoje ou até 14 dias à frente, um por vez.
- **Contagem proposta:** o de uma semana volta **um mês depois do início** do último pousio, de qualquer duração; o de duas, **um ano depois do início** do último de duas. Por mês de calendário, o fim de um mês e o começo do outro dariam duas semanas livres seguidas todo mês. O de uma semana não impede o de duas. Encerrar antes não devolve a vez; cancelar um que ainda não começou, sim.
- **Tudo é opcional**, inclusive práticas e atividades criadas durante o período. Continuam no Hoje, na Semana e no widget, marcadas como opcionais. Feito conta como feito; não feito não vira falta, não pede reposição e não entra na conta.
- **Plantas:** uma semana que **termina em pousio** nunca aumenta a dívida de uma planta, mesmo que tenha começado mal, e vale também para área parada (D-052). Pode até recuperar, se o que foi feito basta. Se o pousio acaba no meio da semana, ela é julgada só pelos dias de fora. Sem sede, fantasma ou vergonha durante o período.
- **Atividades** que passaram da data ficam em aberto, em "De dias anteriores", esperando uma nova data. Remarcadas para fora do pousio, voltam a ser cobradas.
- **Ritmo leve** (no lugar da rega mínima): de 1× a 7× por semana, por prática, só como lembrete. Nunca é cobrado.
- **Passado:** os períodos já encerrados da D-053 continuam contados pelas regras deles (`Respite.everything` = falso); um em curso ou marcado passa às novas na atualização.
- **Balanço:** o que é opcional fica fora das taxas, feito ou não.

## D-056 · Limites das recompensas da semana 🟡 (pedido do usuário; faixas propostas)

- Em Ajustes: **chuva de flores** 100, 95, 90 ou 85% (padrão 100); **beija-flor** de 95 a 70% (padrão 90); **fantasma** de 60 a 20% (padrão 50).
- **Hierarquia garantida no modelo** (`RewardLimits.valid`), não só na tela: chuva nunca abaixo de 85%, beija-flor sempre ao menos 5 pontos abaixo da chuva, fantasma sempre abaixo do beija-flor. Baixar a chuva puxa o beija-flor. Um backup com valores incoerentes é corrigido ao ser lido.
- **Fantasma:** aparece quando a semana já não tem como chegar ao limite, a partir do terceiro dia. Com o padrão, a única diferença é o empate: exatamente metade perdida já não chama o fantasma, porque ainda dá para chegar a 50%.
- Vale na hora: é só a semana corrente, nada do passado muda. "Provocações" continua desligando o fantasma.

## D-057 · Mínimo da semana para a planta não adoecer 🟡 (pedido do usuário; altera a D-034 ✅)

- **Como era:** não havia percentual. Qualquer coisa da área que não chegasse a 100% na semana somava dívida, e a planta mostrava a média das dívidas das coisas da área.
- **Como fica:** a semana encerrada da área inteira (feito ÷ previsto, em ocorrências, a mesma conta da D-028) é comparada com um mínimo: 100, 90, **80 (padrão proposto)**, 70, 60 ou 50%.
- **Regra fixa:** abaixo de 50% a planta sempre adoece, qualquer que seja a escolha ou o valor gravado. Só o pousio é exceção (D-055).
- **Dois degraus:** abaixo de 50% ela piora semana a semana até morrer, no ritmo da tolerância (D-054). Entre 50% e o mínimo escolhido ela adoece, mas não passa de "doente" e nunca morre. Mantém a ideia da D-034: uma coisa falhando entre três adoece a planta, mas não a mata.
- **Vale a partir da semana seguinte** à escolha (`careLimitHistory`), como a tolerância.
- **Atualização:** as semanas anteriores continuam contadas pela regra antiga (`careLimitSince`, esquema 9). Nenhuma planta muda de saúde ao atualizar.
- **Interface:** a planta doente mostra "semana passada: 75% (mínimo 80%)" ou "se recuperando".
- **Mudar a frequência não reescreve o passado:** trocar 3× por 7× por semana transformava semanas cumpridas (3 de 3) em falhas (3 de 7) e, com esta regra, adoeceria plantas. Cada semana encerrada agora usa a frequência registrada na época (`MerakiData.asOf`, com o histórico da D-038).

## D-058 · Jardim ilustrado é o estilo padrão 🟡 (pedido do usuário; substitui o padrão da D-022 ✅)

- Vale para quem instala agora. Quem já usa o app continua com o estilo que tem, e backups anteriores aos estilos (esquema 2) continuam no Orgânico.
- Os três estilos seguem em Ajustes › Aparência, com o Jardim ilustrado primeiro.

## D-059 · Arrastar no cronograma 🟡 (pedido do usuário; detalhes propostos)

Pedido: além de escolher a hora no relógio, ajeitar o cronograma arrastando os blocos, como nos planners.

- **Onde:** Cronograma semanal, vista "Ajustar horários": a mesma grade da folha impressa (abreviações, cores, primeiro dia da semana), grande o bastante para o dedo. A folha e o PDF continuam em "Como sai impresso".
- **Gesto:** segurar e arrastar muda a hora, de 15 em 15 minutos, ou o dia. Deslizar sem segurar continua rolando a tela, e segurar sem mover não muda nada. Perto das bordas a grade rola sozinha.
- **Toque:** escolhe o bloco e abre um painel com início e término exatos, "Editar prática", "Usar nos outros dias" e "Desfazer". A alça embaixo do bloco escolhido muda o término.
- **Vale para o dia arrastado.** Os outros dias da prática só mudam com "Usar nos outros dias".
- **Trocar de dia** muda também o ritmo da prática (de seg/qua para ter/qua). Um dia em que ela já existe é recusado, com aviso; prática de "todo dia" só sobe e desce.
- **Só práticas**, como na folha: atividades têm data, não se repetem toda semana. Práticas "N× por semana" ficam na lista de baixo, porque pôr na grade mudaria o tipo de ritmo delas. O que tem dia mas não tem hora aparece numa faixa e pode ser arrastado para a grade.
- **Histórico (D-038):** cada soltura é uma mudança de horário igual à do formulário, com as mesmas regras para o dia já decidido. Desfazer no mesmo dia não deixa rastro no Balanço.
- **No meio da semana:** a sessão já feita num dia que foi trocado continua contando. Levar um bloco para um dia da semana que já passou faz esse dia contar como não feito nesta semana, como já acontecia pelo formulário.

## D-060 · Telas mais intuitivas, sem tirar nada 🟡 (pedido do usuário; organização proposta)

Pedido: deixar o app mais intuitivo, sem retirar nem empobrecer funções. Só mudou **onde** as coisas ficam; regras, dados e opções são os mesmos.

- **Ajustes** virou um índice curto, que mostra em cada linha o que está valendo: Aparência (estilo, tema, widget), Jardim e recompensas (mínimo, semanas até morrer, recompensas, provocações), Pousio, Dia e semana (virada, começo, reposição), Cronograma, Diário e marcadores, Foco, Backup, Ajuda e sobre. Voltar desfaz um passo de cada vez.
- **Semana:** o cronograma, que ficava no fim da página, vem logo depois do placar. As quatro abas ficam à vista (o Balanço saía da tela). O detalhe do placar fica em "Ver detalhes".
- **Formulários:** primeiro o essencial; prazo e notas (atividade), abreviação e cor (prática), estado, descrição e prazo (projeto novo) ficam em "Mais opções", que diz o que há dentro e já vem aberto quando algum desses campos tem algo escrito.
- **Não mudou:** a barra de baixo, o botão "+", o registro em três estados e as regras do jardim.
- **Garantia:** `FlowTest.everySettingIsStillThereUnderItsSubject` abre cada assunto dos Ajustes e confere os controles da tela única de antes.

## D-061 · Cópias no aparelho, recuperação e lembrete de backup 🟡 (proposta)

- **Problema:** com o arquivo de dados estragado, o app abria vazio e a gravação seguinte passava por cima dele. Uma gravação que falhava não dizia nada.
- **Cópias automáticas:** uma por dia (as 7 últimas) e uma recente, dentro do próprio aparelho (`noBackupFilesDir`). Ajustes › Backup lista e restaura.
- **Arquivo ilegível** nunca é apagado: é posto de lado, o app abre a cópia mais nova que consegue ler e avisa de quando ela é.
- **Gravação que falha** é repetida, e uma barra avisa enquanto não dá certo. Restaurar um backup só acontece se a cópia de segurança do que havia antes puder ser feita.
- **Não substitui o backup:** as cópias se perdem junto com o aparelho ou ao desinstalar. Por isso o Hoje lembra de guardar um arquivo a cada 30 dias (ajustável ou desligado; "Lembrar em 7 dias" adia).

## D-062 · Desfazer exclusões e rascunhos que não se perdem 🟡 (proposta)

- Excluir qualquer coisa mostra "Desfazer" por alguns segundos. Uma nova mudança encerra essa chance, para nunca desfazer algo por engano.
- O que está escrito num formulário sobrevive a girar o aparelho, trocar de app e trocar de aba na folha "+". Fechar com algo não salvo pergunta antes.
- O Diário mostra e procura em todos os registros (antes parava nos mais recentes), 20 dias de cada vez.

## D-063 · Lembretes 🟡 (escopo da seção 8 do domínio; detalhes propostos)

- **Desligados por padrão**, escolhidos item a item. Atividade com data e hora, e prática nos dias com horário: na hora, 10, 30 ou 60 minutos antes. Prática em dias sem horário, ou "N× por semana": a uma hora escolhida.
- **Não toca** para o que já foi marcado (feito, não feito ou "hoje não"), pausado, encerrado ou em pousio, nem quando a meta da semana já foi cumprida.
- **Texto neutro:** o nome e a hora. "Feito", na notificação, faz o mesmo registro do app.
- **Depois da meia-noite**, "Feito" ainda registra no dia do lembrete, no lugar da falta que o app criou sozinho; o que a pessoa marcou não é trocado. Se a semana já terminou, uma prática não se remarca (D-032), e o aviso diz isso.
- **Hora exata:** no Android 14 a permissão de alarme exato vem desligada em instalações novas, e o lembrete pode atrasar alguns minutos. O formulário avisa e leva à configuração.
- **Arrastar para a grade** uma prática que só tinha lembrete a uma hora escolhida o mantém, na hora nova.
- **Atraso:** com o aparelho desligado na hora marcada, ainda toca se for ligado em até uma hora.
- **Permissões:** a de notificar é pedida ao escolher o primeiro lembrete. Nova: `RECEIVE_BOOT_COMPLETED`, para remarcar o próximo depois de reiniciar. Continua sem internet.
- Existe um só alarme por vez, o do próximo lembrete; nada sobre eles é gravado nos dados.

## D-064 · Seções e checklist 🟡 (escopo da seção 8 do domínio; detalhes propostos)

- **Seção** é uma etapa ordenada de um projeto, para agrupar atividades. Não tem planta, prazo nem peso em porcentagem.
- Mostra quantas atividades já foram feitas. Com todas feitas, o app sugere "Concluir", mas quem conclui é a pessoa. Concluída, fica recolhida.
- Excluir a seção mantém as atividades no projeto. Mudar a atividade de projeto a tira da seção.
- **Checklist:** passos simples de uma atividade, um nível. Riscar todos não conclui a atividade.
- **Esquema 10:** nada a converter. O número sobe para que versões anteriores recusem o backup novo em vez de abri-lo e perder esses campos.

## D-065 · Linha do tempo no Hoje 🟡 (escopo da seção 8 do domínio; detalhes propostos)

- Segunda vista do Hoje, ao lado da lista, que continua sendo o padrão. O app lembra a escolha.
- Mostra o que tem horário, com a duração e uma linha em "agora". O que não tem hora continua nas listas de baixo.
- Metas com número aceitam o valor exato (a página em que se está), além do + e do −.
- Com letra grande no Android, o menu, os sete dias e a grade de horas têm um limite de aumento, porque a largura deles é fixa. O resto acompanha.

## D-066 · Versão para iPhone 🟡 (pedida pelo usuário; detalhes propostos)

- Aplicativo web instalável (PWA) no GitHub Pages, em `iphone/`, compilado do mesmo código do Android por um script que só mexe numa cópia. O Android não muda.
- Dados só no aparelho, com o mesmo arquivo de backup do Android.
- Fora, por limite do iPhone: widget, lembretes, Não Perturbe e vibração. O ambiente sonoro fica fora até se confirmar o direito de distribuir os sons.
- Publicação só do pacote pronto, acionada à mão. Diferenças e regras em `iphone/LEIA-ME.md`.
