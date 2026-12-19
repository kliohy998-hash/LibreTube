# HalisTube

**HalisTube** é uma versão renomeada do projeto real e mantido
**LibreTube** (https://github.com/libre-tube/LibreTube), criado para
**assistir vídeos** no Android, inclusive no Galaxy A32. Esta versão
1.1.0 adiciona a aba **HalisTube Shorts**, acesso fácil aos comentários
reais também nos Shorts e um buscador de GIFs animados.

- Base upstream: `libre-tube/LibreTube`, branch `master`, commit
  `fdaac35017df039df00f74571d5375d9e0d9c6e8` (13.200 stars, GPL-3.0 na
  época da escolha, último push upstream em 2026-12-16).
- Fork deste trabalho: `kliohy998-hash/LibreTube`.
- Licença: **GPL-3.0** — o arquivo `LICENSE` foi mantido intacto
  (SHA-256 `3972dc9744f6499f0f9b2dbf76696f2ae7ad8af9b23dde66d6af86c9dfb36986`).
  O HalisTube é software livre sob a mesma licença; o código-fonte completo
  deste fork deve continuar disponível para quem receber o APK. O crédito
  à base original fica registrado aqui e na prova de entrega.
- Pacote Android: `app.halistube.video` — nome visível **HalisTube**,
  versão **1.1.0** (versionCode 1100), ícone roxo com celular vertical e
  play vermelho.
- O namespace Kotlin (`com.github.libretube`) foi mantido de propósito
  para não quebrar o código; o que o usuário vê (nome, ícone, títulos,
  pacote) é HalisTube.

## O que o HalisTube realmente faz

- Busca e assiste vídeos do YouTube com player real **Media3/ExoPlayer**,
  com legendas, qualidade, velocidade e tela cheia já existentes no player.
- **HalisTube Shorts**: aba na barra inferior com vídeos verticais em tela
  cheia e arrastar para cima/baixo para trocar. Um único player é
  compartilhado entre as páginas e toca em repetição. Os itens são reais:
  Shorts das inscrições salvas no aparelho (feed local) e resultado real de
  busca por "#shorts"/"shorts" via NewPipe Extractor, filtrados por marca
  de Short ou duração curta e sem duplicados. Não há vídeos de exemplo.
  Se um vídeo não tocar dentro do feed, a tela mostra o erro e o botão
  "Assistir completo" abre o player completo do app.
- **Comentários reais**: o player completo já tinha a tela de comentários
  (autor, texto, curtidas, fixados, respostas) via NewPipe Extractor; o
  botão "Comentários" dos Shorts abre a mesma tela para aquele vídeo.
  Comentários são somente leitura: não dá para comentar como conta do
  YouTube neste app. A disponibilidade depende da fonte/instância.
- **GIFs reais e animados**: botão "GIFs" no topo da aba Shorts abre a
  busca de GIFs do **Wikimedia Commons** (API pública, grátis e sem chave
  — nenhuma chave Tenor/Giphy está embutida). Só entram arquivos cujo
  MIME é `image/gif`. A grade e a tela cheia usam o decoder de GIF do Coil,
  então o GIF anima de verdade, inclusive no Android 8/9. Tocar abre o GIF
  em tela cheia; segurar compartilha o link do GIF. Imagens animadas que
  vierem em comentários/conteúdo também são exibidas pelo mesmo loader.
- O resto que a base realmente tem continua visível: busca com filtros,
  Em alta (trending), Inscrições, Biblioteca com histórico, playlists/
  favoritos locais e downloads, quando existirem no aparelho.
- Para assistir **não precisa de conta HalisTube**: no modo local dá para
  assistir/buscar direto, com histórico, inscrições e playlists salvos só
  no aparelho. Os vídeos vêm do YouTube por extração local (NewPipe
  Extractor) — é preciso internet. Login opcional numa instância é só para
  sincronizar inscrições/playlists, não é conta HalisTube.
- **Não existe** neste app: postar/enviar vídeo, seguidores, rede social
  HalisTube, curtir/comentar como conta do YouTube. É um cliente para
  assistir, não um serviço de postagem.

## Limites honestos

- Shorts, comentários e GIFs dependem de internet e da fonte (YouTube via
  NewPipe Extractor / Wikimedia Commons); se a fonte estiver fora do ar ou
  bloquear, a tela mostra vazio/erro com botão de tentar de novo.
- A busca de GIFs é do Wikimedia Commons, não do Tenor/Giphy: o catálogo é
  menor e os resultados variam. Nenhuma chave de API de terceiros foi
  embutida no APK.
- O APK deste fork é o build **debug** do GitHub Actions (assinatura de
  desenvolvimento), feito para instalar e testar. Não é build de loja.
- Versões anteriores preservadas: Halis Vídeos 1.0.0 (pacote
  `app.halis.video`) continua sendo a entrega anterior; o HalisTube 1.1.0
  é um pacote novo e convive com ela no aparelho.

## Build

O workflow `.github/workflows/halis-build.yml` compila o APK debug
(`assembleDebug`, arm64-v8a incluído no APK universal) no GitHub Actions.
