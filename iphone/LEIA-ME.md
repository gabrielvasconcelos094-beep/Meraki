# Meraki no iPhone

Versão web (PWA) do app, separada do Android: nada daqui altera `app/`, `core/` ou `designsystem/`.
Endereço: <https://gabrielvasconcelos094-beep.github.io/Meraki/>

- `app/`: o que o iPhone faz de outro jeito, e o script que junta isso com o código do Android.
  - `montar.py`: copia o código do Android para `app/build/obra/`, aplica as trocas na cópia, compila e refaz `site/`.
  - `trocas.py`: cada troca. Se o trecho do Android mudou, `montar.py` para e diz qual foi; confira, ajuste a troca e rode `montar.py --aceitar`.
  - `provas.py`: roda os testes do modelo do Android sobre as peças da web (depois de `montar.py`).
  - `src/kotlin/`: datas, desenho, dados, foco, campo de texto e ponte com o navegador. `src/resources/`: página, service worker, ícones. `src/letras/`: emojis e símbolos (Noto, licença OFL).
- `site/`: o pacote pronto e testado, publicado como está por `.github/workflows/iphone.yml`. `site/teste/` é só o aviso de que o teste acabou.

## Atualizar

1. `python3 iphone/app/montar.py` (precisa de JDK 21; 4 minutos) e `python3 iphone/app/provas.py`.
2. Testar com dados inventados: abrir, anotar, fechar, abrir sem internet, exportar, restaurar e instalar por cima da versão anterior.
3. Commitar `iphone/` e acionar à mão a ação "iPhone" no GitHub.
4. No iPhone, a versão nova baixa numa abertura e entra na seguinte. Os dados não são tocados.

## Regras

- O endereço não pode mudar: os dados ficam presos a ele. Não renomear o repositório, não trocar de dono, não torná-lo particular.
- Outros sites da conta dividem o mesmo armazenamento. Banco, caches, trava e chaves daqui começam com `meraki-app-`. Nunca apagar nem limpar o que não tiver o prefixo.
- Sem `skipWaiting`: arquivos de versões diferentes nunca se misturam.
- Nada vem de fora do pacote. As letras de reserva do Compose viriam do Google; `fontFallbackUrl` aponta para `letras/reserva/`.
- Abertura: o palco não depende das medidas do navegador (ao abrir pelo ícone, o iPhone pode informar altura zero, e o app ficava em branco). O aviso "Abrindo…" só sai com algo desenhado; se não houver, tenta o modo compatível e, por fim, mostra uma tela com o motivo.
- Uma janela por vez grava; a segunda espera.

## O que muda em relação ao Android

- Não há: widget, lembretes, ambiente sonoro, Não Perturbe, vibração. Lembretes de um backup do Android continuam guardados nos dados e voltam com ele.
- Foco: o tempo conta com o app fechado e é registrado na volta, mas não há aviso com a tela bloqueada.
- Backup, PDF e imagem do jardim saem pela folha de compartilhamento. O arquivo de backup é o mesmo do Android, nos dois sentidos. O PDF é uma imagem: o texto não é selecionável.
- Texto: campo do próprio navegador sobre o campo ativo (o do Compose embaralha as letras no motor do Safari).
- Voltar: arrastar da borda esquerda, ou o botão da tela.
- "Sobre" não mostra nome nem e-mail do criador, porque o site é público.
- Há duas compilações: a rápida (Wasm GC, iOS 18.2+) e a compatível (JavaScript). A página escolhe.
