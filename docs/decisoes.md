# Meraki — Registro de decisões

Cada sessão de desenvolvimento começa sem memória das anteriores. Este registro evita redecidir o que já foi decidido.

**Estados:** ✅ aprovada · 🟡 proposta (aguardando aprovação) · ❌ rejeitada · 🔁 substituída

Para mudar uma decisão aprovada, registre uma nova entrada que a substitui; não apague a antiga.

---

## D-001 · Identidade e escopo ✅

O Meraki é um caderno de ofício para projetos pessoais de longa duração, organizado em três verbos: intencionar, planejar e registrar. Escopo do MVP, itens adiados e lista do que não fazer: `dominio.md`, seção 8.

- *Origem:* análise inicial, aprovada pelo usuário.
- *Adiado por decisão do usuário:* biblioteca científica e observações científicas na interface, para depois do MVP.

## D-002 · Modelo conceitual 🟡

Área → Projeto → Seção → Atividade, com Práticas vinculadas e Registro transversal. "Meta" é critério de progresso do projeto, não um nível. Detalhes em `dominio.md`; validação em `cenarios.md`.

Inclui as mudanças vindas dos cenários:

- estado **Planejado**;
- critério de progresso por **posição**;
- promover atividade a projeto;
- mover prática entre contêineres.

## D-003 · O dia: um modelo, duas vistas 🟡

Ordem sempre presente e hora opcional por atividade. Vistas **Lista** (com modo Foco) e **Linha do tempo**. Sem transferência automática de pendências. `dominio.md`, seções 4 e 5.

## D-004 · Stack técnica 🟡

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

## D-005 · Dados: identidade, tempo e exclusão 🟡

- IDs em UUID.
- Todas as entidades têm `createdAt` / `updatedAt` / `deletedAt`, com exclusão lógica.
- Datas planejadas e prazos são **datas locais**; registros são **instante + fuso de origem + dia lógico gravado**.
- Recorrência é regra; nunca se materializam ocorrências futuras.
- Esquema exportado e versionado desde a v1, com testes de migração.

## D-006 · Backup e restauração 🟡

- Formato: **ZIP com `manifest.json`** (versão do esquema, versão do app, data, contagens) **+ um JSON por entidade**. Nunca uma cópia crua do `.db`.
- Exportação e importação pelo seletor de arquivos do sistema (o usuário escolhe o destino).
- Restauração **substitui tudo**, depois de validação e prévia. Mesclar não está previsto.
- Auto Backup do Android ativado como rede de segurança (limite de 25 MB, só o mais recente).
- Teste obrigatório: exportar → importar → igualdade total.
- **Pronto antes do primeiro uso real.**

## D-007 · Privacidade 🟡

O MVP **não declara permissão de internet**. Não há telemetria nem relatórios automáticos de falha.

## D-008 · Build e distribuição dos APKs 🟡

Situação verificada na Fase 0:

- O repositório `Meraki` no GitHub é **público**. O código e a documentação ficam visíveis para qualquer pessoa; os dados pessoais nunca vão para o repositório.
- Neste ambiente de nuvem, o JDK 21 e o Gradle estão disponíveis, mas o host que distribui o Android SDK (`dl.google.com`) está **bloqueado** pela rede do ambiente. O repositório Maven do Google (`maven.google.com`) e o Maven Central estão acessíveis.

Proposta:

1. **Build local** neste ambiente para iteração rápida e testes (unitários, Robolectric, capturas de tela). Isso exige liberar `dl.google.com` na rede do ambiente, uma mudança que o usuário aprova numa tela própria.
2. **GitHub Actions** compila o APK a cada push na branch de desenvolvimento e publica versões de teste como **pre-release** no GitHub. Como o repositório é público, o APK pode ser baixado direto no celular, sem login.
3. APK de *debug* assinado com uma chave de desenvolvimento fixa, para que cada versão atualize a anterior sem desinstalar e **sem perder os dados**.

## D-009 · Direção visual 🟡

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
