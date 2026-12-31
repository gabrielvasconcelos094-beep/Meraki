# Meraki — instruções para sessões de desenvolvimento

App Android de organização pessoal para projetos de longa duração: um caderno de ofício para intencionar, planejar e registrar.

## Leia antes de trabalhar

- `docs/dominio.md`: modelo de domínio e glossário (fonte da verdade conceitual)
- `docs/decisoes.md`: decisões aprovadas (✅) e propostas (🟡). Não contrarie uma decisão ✅ sem registrar uma nova.
- `docs/plano.md`: fases e etapa atual
- `docs/cenarios.md`: cenários reais que o modelo precisa continuar atendendo

## Regras de trabalho

- Decisões importantes são **propostas ao usuário antes** de serem consolidadas. Nada vira ✅ sem aprovação explícita.
- Etapas pequenas, testáveis e documentadas. Não ampliar o escopo além de `dominio.md`, seção 8.
- Código em inglês; textos da interface em português, sempre em `strings.xml`.
- O usuário escreve em português; responda em português.
- Funcionamento offline; nenhuma permissão de internet no MVP.
- Backup e restauração precisam funcionar antes de qualquer uso real com dados.
- Fora de escopo por decisão: biblioteca científica e observações científicas na interface.
- O repositório é público: nunca commitar dados pessoais, chaves ou credenciais.

## Build

- Android SDK em `/opt/android-sdk` (`local.properties`, fora do git); JDK 21.
- `./gradlew test assembleRelease`: testes e APK otimizado em `app/build/outputs/apk/release/`.
- No ambiente de nuvem, o Maven Central responde 429 pelo proxy; um *init script* em `~/.gradle/init.d/` usa o espelho do Google antes dele. Não é configuração do projeto.
- `./gradlew test` roda domínio, repositório, backup, fluxos de interface (`FlowTest`) e capturas.
- `./gradlew :app:recordRoborazziDebug` regrava as capturas de tela das telas (Robolectric, sem emulador) em `app/screenshots/`; confira as imagens antes de commitar mudanças visuais.
- Cada push roda `.github/workflows/android.yml`, que publica o APK como pré-lançamento (`v<versão>-b<nº de commits>`).
- Exceção documentada à regra de credenciais: `app/debug.keystore` é uma chave de teste pública por design (D-012).

## Arquitetura (v0.12.0)

- `:core:model`: entidades (inclui `Skip`, `Tag`, `Goal`), constância, indicadores da semana (`Progress`: feito ÷ devido até hoje, por ocorrências, D-028/D-029), metas por período (`Goal`), migração de esquema (`Migrations`, esquema 10), períodos de pausa/encerramento (`DaySpan`, D-048: o passado não muda quando um item se encerra), semana com primeiro dia configurável e reposição dentro da semana (`Week`, `MakeUp`), registro em três estados (`Mark`, `Records`), encerramento automático (`DayClose`), obstáculos (`Obstacles`), jardim por área com saúde por semanas e 25 espécies (`Species`, `GardenBuilder`, D-034, D-047), quadro de horários (`Timetable`, `Abbr`), cronograma fixo (`Schedule`; mudanças por arraste em `ScheduleEdit`, D-059), análises do Balanço (`Insights`, `Stats`; por intervalo exato, D-050) e histórico de horários (`Schedules`, `ScheduleRecord`, D-038), pousio (`Respite`, D-055), tolerância do jardim (`ToleranceChange`, D-054), mínimo da semana para não adoecer (`CareLimitChange`, D-057) e limites das recompensas (`RewardLimits`, D-056). Lembretes (`Reminders`, D-063: calculados, nunca gravados), `Section` e `ChecklistItem` (D-064), lembrete de backup (`BackupReminder`). Kotlin puro, testado.
- `:designsystem`: três estilos (`UiStyle`: jardim ilustrado, o padrão (D-058), orgânico e pixel). Orgânico: `OrganicLightColors`/`OrganicDarkColors`, `OrganicTypography` (Fraunces + Figtree), ícones de traço (`LineIcons`), plantas vetoriais (`PlantPainter`, `SpeciesPlant`, folhagem em `Foliage`), cenas (`OrganicScenes`), motivos da logo (`Motifs`). Pixel: `PixelCanvas`, `SpeciesArt`, `Sprites`, cenas. `ProjectPalette.style` acompanha o tema (lido também pelo PDF e pelo widget).
- `:app/focus`: Pomodoro com regra automática de Não Perturbe (que permite mídia) e ambiente sonoro (`Ambience`, serviço de mídia em primeiro plano; o som vem de `core/model/.../sound`: `Synth`, `SoundMixer`, `SoundMix`; 60 loops OGG do usuário em `res/raw/amb_*.ogg`, 8 grupos, decodificados por `AmbienceSamples` e guardados em `LoopCache` com orçamento de memória; nada é sintetizado, D-044/D-045; origem e pendências de licença em `docs/sons.md`). `:app/ui/focus/care`: cenas de cuidado da planta nos três estilos (`CareScene`, `CareVector`, `CarePixel`; atos em `Care` no `:core:model`, D-046). `:app/export`: PDF do cronograma semanal. `:app/share`: imagem do jardim para compartilhar (`GardenImage`, `FileProvider`). `:app/widget`: widget Hoje (layout por estilo; alarme na virada do dia).
- Cenas vetoriais: `OrganicScenes.garden` com `Yard` (enquadramento do Jardim, do Hoje e do Foco ilustrados); a cena parada é pintada por `CachedScene` (fora da linha principal; `LocalScenePainter` nos testes) e o que se move fica em `ui/garden/GardenLife`.
- `:app/remind`: um só alarme, o do próximo lembrete (`ReminderScheduler`, `ReminderReceiver`).
- `:app/data`: `MerakiStore` (JSON atômico, cópias diárias e recuperação, D-061), `MerakiRepository` (estado único em `StateFlow`; `markPractice`/`markTask`, `addSession`, `closeDays` (cria faltas e encerra reposições no fim da semana), marcadores, meta; `undoDelete`, D-062), `Backup`. Campo novo em `Task`/`Practice`: copiar em `fromForm` (`Sheets.kt`) e incluir em `TrackChanges`.
- `:app/ui`: telas em Compose; navegação manual em `MerakiApp`; cronograma arrastável em `ui/schedule/ScheduleGrid`; Ajustes em índice e páginas (`SettingsPage`, D-060); editores em folhas inferiores (`ui/editors`, registro em `MarkSheet`). Componentes em `ui/common` se adaptam ao estilo (`pixelPanel`, `PixelIcon`, `PixelLabel`).
- `iphone/`: versão web para iPhone, montada de uma cópia deste código (`iphone/LEIA-ME.md`, D-066). Nunca mudar o Android por causa dela; ao mudar o Android, `python3 iphone/app/montar.py --conferir` diz se alguma troca precisa de ajuste.
