# Sons do ambiente de foco

Arquivos de áudio em `app/src/main/res/raw/` (OGG Vorbis, mono, 32 kHz). Desde a **0.9.5** o catálogo inteiro é o pacote `Sonsdominiopublico.zip` enviado pelo usuário (60 gravações); **nenhum som das versões anteriores continua no app** (inclusive os pássaros sintetizados).

## Procedência e licença (a confirmar)

- O usuário informou que baixou os áudios individualmente, são de **domínio público**, e os enviou em 2026-12.
- **A origem de cada arquivo não foi verificada.** O pacote veio como uma pasta `res/raw` de aplicativo Android (nomes como `nature_rain.mp3`, `instrument_clock.mp3`, mais três XML de configuração do Firebase/Cronet, que **não** foram copiados para o repositório); os MP3 são estéreo de 22 e 32 kHz a ~80 kbps e não trazem metadados de autoria ou licença. Isso não prova nem exclui o domínio público, mas o repositório é público e cada push publica o APK: **o usuário precisa confirmar que tem o direito de distribuir estes arquivos**. Se algum não puder ficar, basta remover o item de `Sound`, o arquivo e o texto.
- Quando houver a fonte e a licença de cada som, registrar aqui (coluna ainda não existe porque a informação não existe).

## Catálogo

Arquivo original = nome dentro do zip. Tratamento = tipo de laço (abaixo). O script está em `tools/sons/convert.py` (precisa do zip original, `ffmpeg` e `numpy`).

| Grupo | Som no app | Arquivo no app | Original | Tratamento | Duração | Tamanho |
|---|---|---|---|---|---|---|
| Chuva | Chuva leve | `amb_rain.ogg` | `nature_rain.mp3` | estacionário | 22 s | 103 KB |
| Chuva | Chuva forte | `amb_heavy_rain.ogg` | `nature_heavy_rain.mp3` | estacionário | 23 s | 103 KB |
| Chuva | Chuva no telhado | `amb_rain_roof.ogg` | `rain_on_roof.mp3` | estacionário | 21 s | 87 KB |
| Chuva | Chuva na janela | `amb_rain_window.ogg` | `rain_on_window.mp3` | estacionário | 38 s | 164 KB |
| Chuva | Chuva na barraca | `amb_rain_tent.ogg` | `rain_on_tent.mp3` | estacionário | 15 s | 63 KB |
| Chuva | Chuva no guarda-chuva | `amb_rain_umbrella.ogg` | `rain_on_umbrella.mp3` | estacionário | 32 s | 141 KB |
| Chuva | Chuva na poça | `amb_rain_puddle.ogg` | `rain_on_puddle.mp3` | estacionário | 23 s | 102 KB |
| Chuva | Trovões | `amb_thunder.ogg` | `nature_thunder.mp3` | esparso | 57 s | 187 KB |
| Água | Mar | `amb_sea.ogg` | `nature_sea.mp3` | estacionário | 27 s | 114 KB |
| Água | Oceano | `amb_ocean.ogg` | `ocean.mp3` | estacionário | 38 s | 161 KB |
| Água | Cachoeira | `amb_waterfall.ogg` | `waterfall.mp3` | estacionário | 25 s | 103 KB |
| Água | Riacho | `amb_stream.ogg` | `nature_water_flow.mp3` | estacionário | 10 s | 55 KB |
| Água | Gotas d’água | `amb_drips.ogg` | `nature_dripping.mp3` | esparso | 17 s | 65 KB |
| Água | Debaixo d’água | `amb_underwater.ogg` | `under_water.mp3` | estacionário | 29 s | 80 KB |
| Vento e campo | Vento | `amb_wind.ogg` | `nature_wind.mp3` | estacionário | 19 s | 77 KB |
| Vento e campo | Vento nas folhas | `amb_leaves.ogg` | `wind_leaves.mp3` | estacionário | 23 s | 90 KB |
| Vento e campo | Sinos de vento | `amb_chimes.ogg` | `wind_chime.mp3` | esparso | 26 s | 69 KB |
| Vento e campo | Neve | `amb_snow.ogg` | `snow.mp3` | estacionário | 23 s | 94 KB |
| Vento e campo | Floresta | `amb_forest.ogg` | `nature_forest.mp3` | estacionário | 33 s | 132 KB |
| Vento e campo | Campo | `amb_grassland.ogg` | `grassland.mp3` | estacionário | 38 s | 155 KB |
| Vento e campo | Fazenda | `amb_farm.ogg` | `farm.mp3` | estacionário | 38 s | 148 KB |
| Vento e campo | Lenha crepitando | `amb_firewood.ogg` | `nature_firewood.mp3` | estacionário | 24 s | 116 KB |
| Animais | Pássaros | `amb_birds.ogg` | `animal_bird.mp3` | estacionário | 34 s | 124 KB |
| Animais | Pássaros II | `amb_birds_2.ogg` | `bird2.mp3` | esparso | 41 s | 151 KB |
| Animais | Pássaros III | `amb_birds_3.ogg` | `bird3.mp3` | esparso | 18 s | 36 KB |
| Animais | Coruja | `amb_owl.ogg` | `animal_owl.mp3` | esparso | 37 s | 19 KB |
| Animais | Grilos | `amb_crickets.ogg` | `animal_cricket.mp3` | estacionário | 18 s | 65 KB |
| Animais | Sapos | `amb_frogs.ogg` | `animal_frog.mp3` | estacionário | 18 s | 69 KB |
| Animais | Cigarras | `amb_cicadas.ogg` | `cicada.mp3` | estacionário | 26 s | 106 KB |
| Animais | Mergulhão | `amb_loon.ogg` | `loon.mp3` | esparso | 22 s | 72 KB |
| Animais | Gaivotas | `amb_seagulls.ogg` | `seagull.mp3` | esparso | 19 s | 63 KB |
| Animais | Baleia | `amb_whale.ogg` | `whale.mp3` | estacionário | 38 s | 106 KB |
| Animais | Lobo | `amb_wolves.ogg` | `wolf.mp3` | esparso | 28 s | 86 KB |
| Animais | Gato ronronando | `amb_purring.ogg` | `cat_purring.mp3` | estacionário | 31 s | 120 KB |
| Ruídos | Ruído branco | `amb_white_noise.ogg` | `white_noise.mp3` | estacionário | 24 s | 89 KB |
| Ruídos | Ruído rosa | `amb_pink_noise.ogg` | `pink_noise.mp3` | estacionário | 22 s | 95 KB |
| Ruídos | Ruído marrom | `amb_brown_noise.ogg` | `brown_noise.mp3` | estacionário | 24 s | 92 KB |
| Ruídos | Batimento cardíaco | `amb_heartbeat.ogg` | `heartbeat.mp3` | rítmico | 28 s | 35 KB |
| Cidade e viagem | Café | `amb_cafe.ogg` | `cafe.mp3` | estacionário | 38 s | 139 KB |
| Cidade e viagem | Multidão | `amb_crowd.ogg` | `crowd.mp3` | estacionário | 36 s | 138 KB |
| Cidade e viagem | Carros passando | `amb_traffic.ogg` | `cars_passing.mp3` | estacionário | 34 s | 132 KB |
| Cidade e viagem | Obra | `amb_construction.ogg` | `construction_site.mp3` | estacionário | 38 s | 145 KB |
| Cidade e viagem | Trem | `amb_train.ogg` | `instrument_train.mp3` | estacionário | 17 s | 72 KB |
| Cidade e viagem | Avião | `amb_airplane.ogg` | `instrument_aircraft.mp3` | estacionário | 22 s | 95 KB |
| Cidade e viagem | Dentro do carro | `amb_car.ogg` | `instrument_car.mp3` | estacionário | 17 s | 64 KB |
| Cidade e viagem | Limpador de para-brisa | `amb_wipers.ogg` | `wiper.mp3` | rítmico | 18 s | 64 KB |
| Casa | Relógio | `amb_clock.ogg` | `instrument_clock.mp3` | rítmico | 10 s | 42 KB |
| Casa | Ventilador | `amb_fan.ogg` | `instrument_fan.mp3` | estacionário | 16 s | 68 KB |
| Casa | Teclado | `amb_typing.ogg` | `instrument_keyborad.mp3` | esparso | 37 s | 166 KB |
| Casa | Secadora | `amb_dryer.ogg` | `dryer.mp3` | estacionário | 10 s | 43 KB |
| Casa | Secador de cabelo | `amb_hair_dryer.ogg` | `hair_dryer.mp3` | estacionário | 21 s | 90 KB |
| Casa | Aspirador de pó | `amb_vacuum.ogg` | `vacuum_cleaner.mp3` | estacionário | 21 s | 85 KB |
| Música e meditação | Guzheng | `amb_guzheng.ogg` | `guzheng.mp3` | música | 56 s | 161 KB |
| Música e meditação | Harpa | `amb_harp.ogg` | `harp.mp3` | música | 56 s | 182 KB |
| Música e meditação | Violino | `amb_violin.ogg` | `violin.mp3` | música | 56 s | 167 KB |
| Música e meditação | Harmonia | `amb_harmony.ogg` | `harmony.mp3` | música | 56 s | 152 KB |
| Música e meditação | Esperança | `amb_hope.ogg` | `hope_for_better.mp3` | música | 56 s | 119 KB |
| Música e meditação | Olhar para dentro | `amb_within.ogg` | `look_within.mp3` | música | 56 s | 163 KB |
| Música e meditação | Boa noite | `amb_sleep_tight.ogg` | `sleep_tight.mp3` | música | 56 s | 125 KB |
| Música e meditação | Sino de meditação | `amb_bell.ogg` | `meditation_bell.mp3` | esparso | 18 s | 39 KB |

## Como os laços foram feitos

Os originais fazem fade-in de ~1 s e fade-out de 1–3 s (feitos para tocar uma vez ou com fusão do próprio aplicativo de origem); repetidos assim, cada volta teria um buraco de volume. Por isso cada arquivo foi tratado conforme o tipo:

- **estacionário** (chuva, água, vento, ruídos, máquinas, ambientes): corta-se as pontas até onde o volume (janelas de 0,1 s) passa de 60% da mediana; a emenda fim→começo é uma **fusão em potência igual de 2 s** já gravada no arquivo; máximo de 40 s.
- **esparso** (corujas, trovões, gotas, sino, pássaros, lobo, gaivotas…): só se tira o silêncio digital das pontas (deixando até 1 s); máximo de 60 s, e quando o original é mais longo (lobo, 79 s; trovões, 81 s) o corte cai na janela mais quieta de 0,25 s (lobo: 28 s; trovões: 57 s) para não picotar um uivo ou um trovão.
- **rítmico** (relógio, batimento, limpador): o laço tem um número inteiro de períodos (período achado por autocorrelação do envelope: 1,0 s no relógio e no batimento; 1,4 s no limpador), para o ritmo não gaguejar na emenda.
- **música** (7 faixas de 72 a 186 s): primeiros 56 s com fusão de 4 s do fim no começo (para a memória; o laço não é a faixa inteira).
- Estéreo → mono pela média; se a média perde mais de 3 dB (fases opostas, ex.: cigarras) usa-se o canal mais forte. Pico limitado a 0,9. OGG Vorbis ~32 kbps; total ≈ 6,3 MB.

## Limites conhecidos

- **Nada foi ouvido nem decodificado num aparelho** nesta versão; a conferência foi por medição (níveis, espectro, emendas) e pelos testes. A decodificação por `MediaCodec` só roda no aparelho.
- **Ruídos:** os nomes vêm do arquivo, mas o espectro não bate: `white_noise` concentra 95% da energia abaixo de ~330 Hz (mais parecido com marrom) e `brown_noise` abaixo de ~60 Hz (rumor quase inaudível em alto-falante de celular). `pink_noise` é o que tem espectro de ruído rosa. Se ao ouvir os nomes parecerem trocados, é só renomear em `strings.xml`.
- Sons de grave forte (marrom, branco, debaixo d'água, neve, ronronar, baleia) ficam fracos em alto-falante pequeno e melhores em fones.
- Os arquivos também ficam no histórico do git; os sons das versões anteriores (WAV/OGG, OpenGameArt, Wikimedia) foram removidos do app, mas continuam em commits antigos.

## Acrescentar ou trocar um som

Crie o item em `Sound` (chave estável: é o que as combinações guardadas usam), o arquivo `amb_<chave>.ogg` em `res/raw`, o mapeamento em `AmbienceSamples.rawId`, e os textos (`sound_<chave>`) em `strings.xml` (e em `Ambience.soundName`). Sons com laço entre 8 e 61 s (`SoundAssetsTest`).
