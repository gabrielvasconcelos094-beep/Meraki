# Sons do ambiente de foco

Origem e condições dos arquivos de áudio em `app/src/main/res/raw/` (OGG Vorbis).

| Arquivo | Som no app |
|---|---|
| `amb_rain.ogg` | Chuva |
| `amb_forest.ogg` | Floresta |
| `amb_wind.ogg` | Vento |
| `amb_river.ogg` | Rio |
| `amb_ocean.ogg` | Oceano |
| `amb_desert_wind.ogg` | Vento do deserto |
| `amb_campfire.ogg` | Fogueira |
| `amb_rain_roof.ogg` | Chuva no telhado |
| `amb_night.ogg` | Noite |
| `amb_city_night.ogg` | Cidade à noite |
| `amb_cave.ogg` | Caverna |
| `amb_dungeon.ogg` | Masmorra |

- **Origem:** pacote `ambient.zip` enviado pelo usuário em 2026-12 (12 loops). Nomes originais sem o prefixo `amb_`.
- **Formato esperado:** OGG Vorbis, mono, 48 kHz (13,2 s cada). `SoundAssetsTest` confere cabeçalho e duração; se o arquivo não decodificar no aparelho, o som fica em silêncio.
- **Licença:** o usuário informou que os 12 sons são públicos (2026-12). Falta registrar aqui a fonte e a licença de cada um (ex.: CC0, CC-BY com crédito), caso a licença exija atribuição. Os WAV da 0.9.1 ainda estão no histórico do git.
## Chuva (trocada na 0.9.3)

Os dois arquivos de chuva do pacote do usuário foram trocados por gravações CC0 do OpenGameArt (ambas com a licença **CC0** indicada na página):

| Som no app | Fonte | Autor | Tratamento |
|---|---|---|---|
| Chuva (`amb_rain.ogg`) | https://opengameart.org/content/amb-rain-loop-2 (`amb_rain2.flac`, gravada com GoPro) | kresiek-the-furry | trecho de 14,4 s a partir de 229 s da gravação, mono, 48 kHz; emenda de 1,2 s (fusão em potência igual) para fechar o laço em 13,2 s; OGG Vorbis q4 |
| Chuva no telhado (`amb_rain_roof.ogg`) | https://opengameart.org/content/rain-gutter-loop (`rain-gutter-loop_0.mp3`, chuva no telhado e na calha) | ogrebane | trecho de 14,4 s a partir de 46 s, mono, 48 kHz (MP3 44,1 kHz reamostrado); mesma emenda; OGG Vorbis q4 |

CC0 não exige crédito; os autores ficam registrados aqui por cortesia e rastreabilidade. O acesso a `opengameart.org` foi liberado no ambiente de desenvolvimento só para isso.

## Animais e trovões (0.9.4)

Todos de domínio público ou CC0, conferidos na página de origem. Os arquivos viraram laços mono de 48 kHz em OGG Vorbis q4.

| Som no app | Fonte | Licença / autor | Tratamento |
|---|---|---|---|
| Lobos (`amb_wolves.ogg`) | Wikimedia Commons, "Wolf howls.ogg" (fws.gov) | domínio público (PD-USGov-FWS), U.S. Fish & Wildlife Service | 28,3 s estéreo → mono; emenda de 1,5 s → 26,8 s |
| Corujas (`amb_owls.ogg`) | Wikimedia Commons, "Barred Owl, Yellowstone National Park.oga" | domínio público, National Park Service | a frase de 5,3 s repetida duas vezes (a segunda 6% mais grave) sobre um fundo de ruído com o mesmo espectro do silêncio da gravação; laço de 25 s |
| Corvos (`amb_ravens.ogg`) | Wikimedia Commons, "Yellowstone sound library - Common Raven - 001.mp3" | domínio público, NPS / David Restivo | gravação de 12,6 s + trecho de fundo + os grasnidos reaproveitados (7% mais lentos); laço de 28 s. O fundo tem borbulhar de fontes termais, ao longe |
| Grilos (`amb_crickets.ogg`) | https://opengameart.org/content/crickets-ambient-noise-loopable | CC0, wolfgang | mono, emenda de 0,6 s |
| Trovões e raios (`amb_thunder.ogg`) | https://opengameart.org/content/rain-long-thunder | CC0, wuxiascrub | 32 s finais da gravação de 44 s (chuva leve, trovão forte aos 10 s e retumbar), emenda de 1,5 s → 31 s |

Patos: não há gravação livre (CC0 ou domínio público) nos bancos consultados (OpenGameArt e Wikimedia Commons). Gansos e sapos de domínio público existem no Commons, mas o servidor limitou os downloads (erro 429) e eles não foram baixados.

- **Pássaros:** não há arquivo; são sintetizados no aparelho (`Synth`).
- **Trocar um som:** substitua o arquivo mantendo o formato e o nome; para acrescentar um, crie o item em `Sound`, o arquivo em `res/raw`, o mapeamento em `AmbienceSamples` e os textos em `strings.xml`.
