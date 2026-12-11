# Meraki — Sistema visual "Jardim"

Referência de design para o módulo `:designsystem`. **A partir da v0.2 vale D-015 (pixel art)**: as seções abaixo sobre seixos, flores vetoriais, Fraunces e "sem sombras" são históricas. Resumo atual:

- Arte: `Pixels.kt` (tela de pixels), `Plants.kt` (plantas em vasos), `Scenes.kt` (jardim, canteiro, faixa do Hoje), `PixelIcons.kt` (ícones 12×12).
- Tipos: títulos e rótulos em Jersey 15 (pixel, OFL; substituiu a Pixelify Sans na 0.9.2 por legibilidade) (`PixelLabel`); texto em Figtree.
- Painéis: `pixelPanel` (borda 2 dp, sombra dura de 4 dp, cantos 14 dp) sobre fundo creme `#FBF3DC`; tema escuro em verde-noite.
- Escala das cenas: um pixel da arte ≈ 2 dp (`sceneScale`).

Decisão anterior: D-011.

## Princípios

1. **A forma orgânica tem significado.** O seixo identifica o projeto; a flor mostra o ritmo da prática; o tamanho mostra o tempo. Não há manchas decorativas.
2. **Cor com parcimônia.** Superfícies neutras. A cor de projeto aparece em seixos, flores, barras de progresso e itens com horário.
3. **Profundidade sem sombra.** Chão (fundo) e superfície (cartões) se distinguem pelo tom.
4. **Calma.** Nada de vermelho de alarme, exclamações ou contadores de sequência.

## Cores neutras

| Token | Claro | Escuro | Uso |
|---|---|---|---|
| `ground` | `#F4F2EC` | `#141916` | fundo das telas |
| `surface` | `#FFFFFF` | `#1D231F` | cartões, listas |
| `sunken` | `#ECEAE2` | `#272E29` | controles segmentados, cápsulas, trilhas |
| `line` | `#E6E3DA` (`#EEEBE3` dentro de cartões) | `#2B332D` | divisórias |
| `ink` | `#1E2721` | `#ECEEE7` | texto principal; navegação (claro) |
| `ink2` | `#4D574F` | `#B9C0B6` | texto secundário |
| `ink3` | `#626B63` | `#9AA298` | texto terciário, contornos de caixa de seleção |
| `brand` | `#CFDFC6` | `#CFDFC6` | botão de adicionar |

Contraste: `ink2` e `ink3` passam 4,5:1 sobre `ground` e `surface` nos dois temas.

## Paleta de projetos

Cada cor tem quatro tons. O texto sobre a superfície clara usa a tinta da mesma cor.

| Nome | Superfície clara | Acento | Tinta | Superfície escura |
|---|---|---|---|---|
| Damasco | `#F1D2B6` | `#C98F62` | `#4A3423` | `#4A3526` |
| Sálvia | `#CFDFC6` | `#7FA36F` | `#2E3F28` | `#33402E` |
| Lavanda | `#D9D4EE` | `#8C82C4` | `#332C57` | `#36324F` |
| Rosa | `#F2CED5` | `#C98393` | `#4F2731` | `#4C3138` |
| Névoa | `#CBE1E7` | `#6FA2B0` | `#1F3C44` | `#2D4147` |
| Mostarda | `#EEDDA6` | `#C2A245` | `#4A3D12` | `#4A4128` |
| Argila | `#E7C7BC` | `#B57C6A` | `#4A2A20` | `#47322B` |
| Menta | `#C6E4D6` | `#62A88A` | `#1D4031` | `#2B4238` |
| Céu | `#CFDAF2` | `#7390CF` | `#1F2F57` | `#2E3750` |
| Malva | `#E0D3E3` | `#A383AB` | `#3F2A45` | `#3F3343` |
| Areia | `#E6DFCF` | `#A8987A` | `#3E3626` | `#3D3830` |
| Pedra | `#D6D9D4` | `#868D84` | `#2C302B` | `#353833` |

No tema escuro, seixos e pétalas cheias usam a superfície clara (o pastel), e as pétalas vazias usam a superfície escura.

## Tipografia

| Token | Fonte | Tamanho / altura | Peso | Uso |
|---|---|---|---|---|
| `display` | Fraunces (SOFT 100, opsz 144) | 36 / 38 | 500 | data do Hoje, títulos de tela |
| `title` | Fraunces (SOFT 100) | 21 / 26 | 500 | títulos de seção |
| `reading` | Fraunces (SOFT 100) | 17 / 24 | 400 | intenção do projeto, notas do diário |
| `body` | Figtree | 16 / 22 | 500 | títulos de atividade |
| `bodyStrong` | Figtree | 15 / 20 | 700 | nomes em cartões |
| `label` | Figtree | 14 / 18 | 600–700 | botões, abas |
| `support` | Figtree | 13 / 18 | 400 | metadados |
| `caption` | Figtree | 11–12 / 16 | 600 | dias da semana, legendas |

As fontes são variáveis, com licença OFL, e vão **embutidas no app** para funcionar offline.

## Forma

- Cantos: `14` (pequeno), `20` (linhas destacadas), `24` (cartões), pílula.
- Espaçamento: base 4 (`4, 8, 12, 16, 20, 24, 32`). Margem lateral das telas: 20.
- Área de toque mínima: 44×44; botões principais com 48–60.

### Seixo

Forma superelíptica com quatro raios assimétricos, derivados do `id` do projeto (determinística). Na implementação será um `Shape` do Compose gerado a partir de uma semente. Estados:

| Estado | Desenho |
|---|---|
| Ativo | preenchido com a superfície clara, contorno no acento |
| Planejado | só o contorno, tracejado |
| Em pausa | hachura diagonal suave |
| Concluído | preenchido com o acento e ✓ |

### Flor

N pétalas elípticas ao redor de um centro, uma por sessão esperada na semana (até 7). Pétalas cheias = sessões feitas. No ritmo de dias fixos, as pétalas correspondem aos dias escolhidos.

### Estações

Uma fileira de seixos, um por semana; o tamanho é proporcional às horas dedicadas. Semanas em pausa aparecem como um círculo pequeno tracejado.

## Navegação

Barra flutuante em pílula (cor `ink` no tema claro, `sunken` no escuro) com três destinos: Hoje, Projetos e Diário. O destino ativo vira uma cápsula clara com ícone e rótulo. Ao lado, o botão circular de adicionar (`brand`). A captura abre como uma folha inferior com três abas: Atividade, Registro e Projeto.
