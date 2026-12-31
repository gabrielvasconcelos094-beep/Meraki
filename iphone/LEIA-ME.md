# Meraki no iPhone

Versão web (PWA) do app, separada do Android: nada daqui altera `app/`, `core/` ou `designsystem/`.

- `site/`: o pacote pronto, publicado como está por `.github/workflows/iphone.yml` (por enquanto, só acionado à mão).
- `teste/`: a página que descobre, num iPhone de verdade, o que não dá para provar no computador. `teste/montar.sh` copia o código do Android para `teste/build/`, junta as peças da web e refaz `site/teste/`.

## Regras

- O endereço não pode mudar depois do primeiro uso real: os dados ficam presos a ele. Não renomear o repositório, não trocar de dono, não torná-lo particular.
- Outros sites da conta dividem o mesmo armazenamento. Bancos, caches, travas e chaves daqui começam com `meraki-teste-` (o app usará outro prefixo próprio). Nunca apagar o que não tiver o prefixo.
- Sem `skipWaiting`: a versão nova baixa numa abertura e entra na seguinte.

## O que os testes mostraram

- No motor do Safari (WebKitGTK 2.52), o campo de texto do Compose embaralha as letras ao digitar rápido; o campo nativo do navegador, não. O app completo deve usar campos nativos.
- O arquivo de dados gerado na web é idêntico ao do Android para os mesmos dados.
