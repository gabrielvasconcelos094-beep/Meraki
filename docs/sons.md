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
- **Pássaros:** não há arquivo; são sintetizados no aparelho (`Synth`).
- **Trocar um som:** substitua o arquivo mantendo o formato e o nome; para acrescentar um, crie o item em `Sound`, o arquivo em `res/raw`, o mapeamento em `AmbienceSamples` e os textos em `strings.xml`.
