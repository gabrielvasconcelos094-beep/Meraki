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

## Arquitetura (v0.3)

- `:core:model`: entidades, constância, semana e reposição (`Week`, `MakeUp`), jardim por área (`GardenBuilder`), quadro de horários (`Timetable`, `Abbr`), cronograma fixo (`Schedule`). Kotlin puro, testado.
- `:designsystem`: pixel art por código (`PixelCanvas`, `SpeciesArt` com 15 espécies, `Sprites`, cenas).
- `:app/focus`: Pomodoro com regra automática de Não Perturbe, alarme e notificações. `:app/export`: PDF do cronograma semanal (`ui/schedule` mostra a prévia). `:app/widget`: widget Hoje.
- `:app/data`: `MerakiStore` (JSON atômico), `MerakiRepository` (estado único em `StateFlow`), `Backup`.
- `:app/ui`: telas em Compose; navegação manual em `MerakiApp`; editores em folhas inferiores (`ui/editors`).
