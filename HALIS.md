> **Atualização:** a versão atual é o **HalisTube 1.1.0** (`app.halistube.video`) — veja `HALISTUBE.md`. Este arquivo ficou como registro da versão Halis Vídeos 1.0.0.

# Halis — vídeos (fork do LibreTube)

Este repositório é o **Halis**, uma versão renomeada do projeto real e mantido
**LibreTube** (https://github.com/libre-tube/LibreTube), criado para **assistir
vídeos** no Android, inclusive no Galaxy A32.

- Base upstream: `libre-tube/LibreTube`, branch `master`, commit
  `fdaac35017df039df00f74571d5375d9e0d9c6e8` (13.200 stars, GPL-3.0 na época
  da escolha, último push upstream em 2026-12-16).
- Licença: **GPL-3.0** — o arquivo `LICENSE` foi mantido intacto (SHA-256
  `3972dc9744f6499f0f9b2dbf76696f2ae7ad8af9b23dde66d6af86c9dfb36986`).
  Este Halis é software livre sob a mesma licença; o código-fonte completo
  deste fork deve continuar disponível para quem receber o APK.
- Pacote Android: `app.halis.video` — nome visível **Halis**, versão
  **1.0.0** (versionCode 1000), ícone roxo com a letra H.
- O namespace Kotlin (`com.github.libretube`) foi mantido de propósito para
  não quebrar o código; o que o usuário vê (nome, ícone, título) é Halis.

## O que o Halis realmente faz

- Busca e assiste vídeos do YouTube com player real **Media3/ExoPlayer**,
  inclusive vídeos verticais em tela cheia e modo picture-in-picture.
- Para assistir **não precisa de conta Halis**: na tela inicial dá para
  escolher o modo local/sem sincronização e assistir/buscar direto, com
  histórico, inscrições e playlists salvos só no aparelho.
- Os vídeos vêm do YouTube por meio das instâncias públicas/configuráveis
  que o LibreTube usa (padrão: `pipedapi.kavin.rocks`) e/ou da extração
  local (NewPipe Extractor). É preciso internet. Se uma instância cair, dá
  para trocar a instância nas configurações com a ajuda de um adulto.
- Curtir/comentar como conta do YouTube, postar/enviar vídeo e ter
  seguidores **não existem neste app**: não há rede social Halis embutida
  nem servidor próprio. Login opcional numa instância Piped é só para
  sincronizar inscrições/playlists entre aparelhos, não é conta Halis.

## Como assistir humor e gameplay

Na busca, procure por exemplo por "humor", "gameplay Roblox" ou pelo nome
de um canal. Os resultados são vídeos reais do YouTube, não exemplos
inventados pelo app.

## Build

O workflow `.github/workflows/halis-build.yml` compila o APK debug
(`assembleDebug`, arm64-v8a incluído no APK universal) no GitHub Actions.
O APK é assinado com a chave debug de desenvolvimento — serve para instalar
e testar no aparelho, não é versão de loja.
