# Sons do ambiente de foco

Origem e condições dos arquivos de áudio em `app/src/main/res/raw/`.

| Arquivo | Som no app |
|---|---|
| `amb_rain.wav` | Chuva |
| `amb_forest.wav` | Floresta |
| `amb_wind.wav` | Vento |
| `amb_river.wav` | Rio |
| `amb_ocean.wav` | Oceano |
| `amb_desert_wind.wav` | Vento do deserto |
| `amb_campfire.wav` | Fogueira |
| `amb_rain_roof.wav` | Chuva no telhado |
| `amb_night.wav` | Noite |
| `amb_city_night.wav` | Cidade à noite |
| `amb_cave.wav` | Caverna |
| `amb_dungeon.wav` | Masmorra |

- **Origem:** pacote `ambient.zip` enviado pelo usuário em 2026-12 (12 loops). Nomes originais sem o prefixo `amb_`.
- **Formato exigido:** WAV PCM 16 bits, mono, 48 kHz (13,2 s cada). `AmbienceSamples.parseWav` recusa outros formatos e o som vira silêncio; `SoundAssetsTest` confere que todos carregam.
- **Licença: a confirmar.** O repositório é público. O usuário precisa confirmar que tem o direito de redistribuir estes arquivos (autoria própria, CC0 ou licença que permita) e registrar aqui a fonte e a licença. Se não puder, os arquivos devem ser removidos do repositório e do histórico.
- **Pássaros:** não há arquivo; são sintetizados no aparelho (`Synth`).
- **Trocar um som:** substitua o arquivo mantendo o formato e o nome; para acrescentar um, crie o item em `Sound`, o arquivo em `res/raw`, o mapeamento em `AmbienceSamples` e os textos em `strings.xml`.
