# Changelog — Projeto Tablet (`Amazon Jem`)

Todas as etapas do projeto de recuperação e otimização do Kindle Fire HD 8.9" são registradas aqui em ordem cronológica.

---

## [2026-12-07] — Etapa 0: Conexão ADB, Diagnóstico Inicial e Baseline (*Antes*)

### Feito
- Estabelecida conexão ADB via Wi-Fi com o tablet em `192.168.1.9:5555` (após alinhar PC e tablet na mesma rede Wi-Fi 2.4 GHz e autorizar a chave RSA no dispositivo).
- Coletadas informações completas de hardware, ROM (`LineageOS 11-20200527-UNOFFICIAL-jem` / Android `4.4.4`), kernel (`3.0.72+`), partições (`df`), uso de memória (`dumpsys meminfo`), swap/zram (`128 MB`) e lista completa dos `85` pacotes instalados.
- Capturados 4 prints de referência (*antes*) em `1920x1200`:
  - `screenshots/antes/01-tela-inicial.png`
  - `screenshots/antes/02-home-launcher.png`
  - `screenshots/antes/03-sobre-tablet.png`
  - `screenshots/antes/04-servicos-em-execucao.png`
- Criados os arquivos iniciais de documentação do projeto:
  - `README.md`
  - `ESTADO_ATUAL.md`
  - `CHANGELOG.md`

### Principais achados do diagnóstico
- RAM total de `804.448 kB` (~785 MB), com apenas ~48 MB livres em repouso (`free` + `buffers` via `free`, ou ~51,6 MB `free` no `dumpsys meminfo`).
- Pacote GApps (`com.google.android.gms`, `com.android.vending`, `com.google.process.gapps`, etc.) consumindo ~245 MB de RAM em segundo plano.
- Serviços de telefonia (`com.android.phone`, `com.android.smspush`) e extras do CyanogenMod ativos mesmo sem modem celular.

### Próximos passos planejados
- Definir estratégia de enxugamento (desativação/remoção segura de GApps, telefonia e bloatware, backup prévio, launcher leve e tuning de `zram`/sistema).
- Capturar novos prints (*depois*) e comparar métricas de RAM, boot e fluidez.

---

## [2026-12-07] — Etapa 1: Backup de Segurança

### Feito
- Criado backup das partições críticas diretamente no tablet em `/sdcard/backup/`:
  - `boot.img` (`8.388.608 bytes` / `8,0 MB`)
  - `recovery.img` (`8.388.608 bytes` / `8,0 MB`)
  - `system_backup.tar.gz` (`283.641.413 bytes` / `~270 MiB`)
  - `packages_full.txt` (`5.634 bytes`)
- Copiados `boot.img`, `recovery.img` e `packages_full.txt` para `backup/` no computador.
- Criado `.gitignore` para impedir que imagens de partição, backups e APKs sejam enviados ao GitHub.

---

## [2026-12-07] — Etapa 2: Enxugamento do Sistema e Novo Launcher (*Modo Viagem*)

### Feito
- Desativados via `pm disable` (reversível) **42 pacotes** desnecessários para o modo carro/Wi-Fi:
  - Conjunto **GApps** (`gms`, `vending`, `gsf`, `gsf.login`, `backuptransport`, `feedback`, `onetimeinitializer`, `partnersetup`, `setupwizard`, `syncadapters.*`)
  - Serviços de telefonia e extras do sistema (`phone`, `providers.telephony`, `smspush`, `voiceplus`, `theme.chooser`, `themes.provider`, `lockclock`, `updater`, `account`, `printspooler`, `dreams.*`, live wallpapers, `email`, `exchange`, `camera2`, `videoeditor`, `calculator2`, `calendar`, `contacts`, `apollo`).
  - Launchers originais (`com.cyanogenmod.trebuchet` e `org.cyanogenmod.launcher.home`) após validação do novo launcher.
- Reduzidas as escalas de animação do sistema para `0` (`window_animation_scale`, `transition_animation_scale`, `animator_duration_scale`).
- Desenvolvido, compilado (`launcher/`) e instalado o launcher nativo **Modo Viagem** (`com.projeto.carlauncher`, APK de `17 KB`, compatível com Android 4.4.4 / API 19):
  - Interface escura em paisagem (`sensorLandscape`) com relógio, status de Wi-Fi e bateria.
  - 3 cartões grandes e diretos: **YouTube** (abre `m.youtube.com` no Chrome), **Meus Videos** (Galeria para vídeos offline) e **Leitura PDF** (`Simple PDF Reader`).
  - Botões **Arquivos** e **Configuracoes** protegidos por toque longo para evitar alterações acidentais durante a viagem.
- Capturado print do resultado em `screenshots/depois/01-modo-viagem-home.png`.

### Comparativo Antes vs. Depois (Métricas observadas)

| Métrica | Antes (Baseline) | Depois (Otimizado) |
| --- | --- | --- |
| **RAM Livre (`free` `-/+ buffers`)** | `48.464 kB` (~47 MB) | `130.992 kB` (~128 MB) |
| **Uso de RAM do Launcher** | `58.656 kB` (`Trebuchet`) | `5.646 kB` (`CarLauncher`) |
| **Processos GApps em RAM** | `~245 MB` | `0 kB` (desativados) |
| **Animações de janela/transição** | `1.0x` | `0` (instantâneo) |

> *Observação*: Após uma reinicialização do tablet, o consumo tende a cair ainda mais (ex.: `com.android.phone`, que ainda estava em memória com `19.597 kB`, não será mais iniciado no boot).

---

## [2026-12-07] — Etapa 3: Launcher v2.0 (*Modo Viagem* Completo)

### Feito
- Redesenhada a tela inicial (`MainActivity.java`) em grade **2x2 dinâmica** (`25 KB` no APK final):
  - Saudação dinâmica por horário (*Bom dia / Boa tarde / Boa noite! Boa viagem*) + relógio, Wi-Fi e bateria.
  - Animação elástica ao toque nos cartões e badges de categoria.
  - **YouTube Kids** (`ONLINE`): abre `https://www.youtubekids.com` via **Chrome Custom Tabs** (tela limpa, sem barra de multi-abas); toque longo abre `m.youtube.com`.
  - **Meus Vídeos** (`OFFLINE`): abre a Galeria de vídeos salvos.
  - **Biblioteca** (`LEITURA`): nova tela (`LibraryActivity.java`) + leitor próprio (`ReaderActivity.java`) com 4 histórias clássicas prontas offline, leitor de texto com temas **Sépia / Noturno / Claro** e controle de fonte (`A-` / `A+`), detecção automática de PDFs locais e acesso direto a bibliotecas gratuitas de domínio público (**Domínio Público Brasil**, **Project Gutenberg**, **Open Library**).
  - **Jogos Retrô** (`EMULADOR`): detecção automática de emuladores instalados (`Snes9x EX+`, `RetroArch`, `NES.emu`, `MD.emu`, `GBA.emu`, `ePSXe`, etc.) com aviso orientativo caso nenhum esteja instalado ainda.
- Atualizados os prints em `screenshots/depois/`:
  - `01-modo-viagem-home.png`
  - `02-biblioteca.png`
  - `03-leitor-proprio.png`

---

## [2026-12-08] — Etapa 4: Polimento de Interface, Modo Imersivo, Certificados SSL e Tuning de Memória (ZRAM + LMK)

### Feito
1. **Interface, Acentuação UTF-8 e Modo Imersivo (`launcher/` — v2.1, `29 KB`)**:
   - Corrigida normalização de quebras de linha em `ReaderActivity.java` (`\n\n` reais em vez de escapes literais).
   - Revisadas todas as strings para acentuação correta em português com compilação explícita `javac -encoding UTF-8`.
   - Implementado **Immersive Sticky Mode** (`SYSTEM_UI_FLAG_IMMERSIVE_STICKY | HIDE_NAVIGATION | FULLSCREEN`) em `MainActivity`, `LibraryActivity` e `ReaderActivity` (`onCreate`, `onResume` e `onWindowFocusChanged`), removendo a barra preta inferior de navegação.
2. **Ergonomia de Viagem e Controles Rápidos**:
   - Adicionados controles visuais de **Brilho (`☀-`/`☀+`)** e **Volume (`Vol-`/`Vol+`)** na barra superior do launcher (com indicador em tempo real) e na barra do leitor (`ReaderActivity`).
   - Adicionada **Trava de Toque (`🔒 Travar Tela`)** com sobreposição em tela cheia que exige toque longo contínuo de **3 segundos** para desbloquear.
3. **Estratégia Offline-First, SSL e Conteúdo Local**:
   - Cartão de vídeo online prioriza clientes nativos leves para Android 4.4 (`org.schabi.newpipelegacy`, `org.schabi.newpipe`, `free.rm.skytube.legacy`, `free.rm.skytube.extra`, `com.google.android.apps.youtube.kids`) com fallback para Chrome Custom Tabs (`youtubekids.com`).
   - Instalados certificados raiz modernos em `/system/etc/security/cacerts/` (`chmod 644`, `root:root`): **ISRG Root X1** (`6187b673.0`) e **ISRG Root X2** (`8794b4e3.0`).
   - Acervo offline ampliado para **7 histórias completas em português** e varredura automática de `.pdf` e `.txt` em `/sdcard/Books/`, `/sdcard/Download/`, `/sdcard/Documents/` e `/sdcard/Documentos/` (com leitura de `.txt` direto no `ReaderActivity`).
   - Garantidas as pastas `/sdcard/Movies/`, `/sdcard/Books/` e `/sdcard/ROMs/`, com orientações claras quando não há vídeo offline ou emulador instalado.
   - Removido arquivo de vídeo corrompido antigo (`/sdcard/bluetooth/*Peppa*`, `~378 MiB`), elevando espaço livre em `/data` para `11,7 GB`.
4. **Tuning Persistente de Memória (`scripts/99tuning` -> `/system/etc/init.d/99tuning`)**:
   - ZRAM redimensionado de `128 MB` para **`256 MB`** (`262.140 kB`).
   - `vm.swappiness = 85` e `vm.vfs_cache_pressure = 100`.
   - `lowmemorykiller/parameters/minfree` ajustado para `4096,6144,8192,12288,16384,24576` (com reaplicação após inicialização do `ActivityManagerService`).
   - Persistido `service.adb.tcp.port = 5555` no boot para manutenção remota via ADB Wi-Fi.
5. **Validação Pós-Reboot (`adb reboot`)**:
   - Reconexão ADB automática validada pós-boot (`uptime: 00:01:40`).
   - Confirmado `0` processos GApps/Trebuchet ativos; `com.android.phone` (persistente no AOSP) reduzido de `19.811 kB` para `7.122 kB`.
   - Capturados novos prints finais em `screenshots/depois/` (`01-modo-viagem-home.png`, `02-biblioteca.png`, `03-leitor-proprio.png`).

### Comparativo Final (Antes vs. Pós-Reboot Etapa 4)

| Métrica | Antes (Etapa 0) | Depois (Etapa 4 Pós-Reboot) |
| --- | --- | --- |
| **RAM Livre (`free` `-/+ buffers`)** | `48.464 kB` (~47 MB) | `308.656 kB` (**~301 MB**) |
| **ZRAM (Swap em RAM)** | `128 MB` (`131.068 kB`) | **`256 MB`** (`262.140 kB`) |
| **`vm.swappiness`** | `60` | `85` |
| **LMK `minfree`** | `12288,15360,18432,21504,24576,30720` | `4096,6144,8192,12288,16384,24576` |
| **Processos GApps em RAM** | `~245 MB` | `0 kB` |
| **Certificados ISRG Root X1/X2** | Ausentes | Instalados (`6187b673.0`, `8794b4e3.0`) |
| **Barra de Navegação no Launcher** | Visível | Oculta (*Immersive Sticky*) |

---

## [2026-12-08] — Etapa 5: Apps Nativos Reais (YouTube + RetroArch), Livros Completos por Capítulos e Painel Vivo

### Feito
1. **YouTube Nativo Real (Sem Dependência de Chrome)**:
   - Baixados e instalados via ADB dois clientes nativos leves compatíveis com Android 4.4.4 (API 19):
     - **SkyTube Legacy v3.004** (`free.rm.skytube.legacy.extra`, `minSdk 14`, `10 MB`)
     - **NewPipe Legacy v0.20.8** (`org.schabi.newpipelegacy`, `minSdk 19`, `7,9 MB`)
   - Cartão **YouTube** do launcher abre o cliente nativo diretamente via Intent explícita (toque longo alterna para o cliente secundário).
2. **Emulador ARMv7 Real + 6 Jogos Jogáveis em `/sdcard/ROMs/`**:
   - Baixado e instalado **RetroArch v1.22.2** (`com.retroarch`, F-Droid, `minSdk 16`, `armeabi-v7a`, `29,5 MB`) e validada abertura (`RetroActivityFuture`).
   - Baixados e enviados para `/sdcard/ROMs/` **6 jogos homebrew open-source** jogáveis (`.gbc` / `.gb`): *Speed Kidd*, *Augury*, *Dont Cross the Bridge*, *DREADHOLLOW MANOR*, *Koro* e *Pocket Dragster*.
3. **8 Livros Completos em Português + Leitor Completo (`BookRepository.java`, `LibraryActivity.java`, `ReaderActivity.java`)**:
   - Criado script [`scripts/fetch_books.py`](scripts/fetch_books.py) para baixar obras completas de domínio público (Project Gutenberg), remover cabeçalhos/rodapés de licença, estruturar em capítulos e salvar em `/sdcard/Books/*.book.json`:
     - *Pérolas e Diamantes: Contos Infantis* — Irmãos Grimm (`6 capítulos`, `74.575 caracteres`)
     - *Da Terra à Lua* — Júlio Verne (`49 capítulos`, `357.027 caracteres`)
     - *As Minas de Salomão* — H. Rider Haggard (`56 capítulos`, `339.858 caracteres`)
     - *Iracema* — José de Alencar (`99 capítulos`, `174.051 caracteres`)
     - *Dom Casmurro* — Machado de Assis (`169 capítulos`, `369.590 caracteres`)
     - *Histórias Sem Data* — Machado de Assis (`37 capítulos`, `296.518 caracteres`)
     - *Contos* — Eça de Queirós (`63 capítulos`, `411.550 caracteres`)
     - *Memórias Póstumas de Brás Cubas* — Machado de Assis (`177 capítulos`, `353.633 caracteres`)
   - Evoluído o `ReaderActivity.java` com **Sumário interativo**, navegação **Capítulo Anterior / Próximo Capítulo**, salvamento automático de capítulo, scroll e porcentagem em `SharedPreferences`, margens confortáveis (`1.4x` entre linhas) e 4 temas (**Sépia**, **Papel**, **Noturno**, **AMOLED**).
4. **Redesign Completo da Home (`MainActivity.java` — `33 KB` no APK)**:
   - Layout de painel vivo em 2 colunas aproveitando `1920x1200`:
     - **Esquerda**: 4 cartões principais com contadores dinâmicos (*YouTube App Nativo*, *Meus Vídeos*, *Biblioteca — 8 livros*, *Jogos Retrô — 6 jogos*).
     - **Direita**: painel **Continuar Lendo** (capa gerada, autor, capítulo e barra de progresso real), **Prateleira de Livros Completos** (4 capas clicáveis) e **Jogos & Vídeos Prontos** (atalhos diretos para ROMs em `/sdcard/ROMs/` e miniaturas de vídeos via `ThumbnailUtils`).
5. **Validação e Capturas de Tela**:
   - Validada abertura de `org.schabi.newpipelegacy`, `com.retroarch` e `ReaderActivity` com livro completo em capítulos.
   - Atualizados os prints finais em `screenshots/depois/` (`01-modo-viagem-home.png`, `02-biblioteca.png`, `03-leitor-proprio.png`).

### Refinamento Etapa 5.1 — Substituição do SkyTube, Capas Reais e Ícones Personalizados
- **Substituição do SkyTube Legacy**: desinstalado `free.rm.skytube.legacy.extra` e instalados **BraveNewPipeLegacy Conscrypt** (`com.github.bravenewpipe`, `v0.23.3-2.1.6`, `minSdk 19`) como cliente principal e **SmartTube Stable ARMv7** (`org.smarttube.stable`, `v32.80`, `minSdk 17`) como secundário (toque longo no cartão YouTube).
- **Capas reais e thumbnails**: baixadas, otimizadas e enviadas ao tablet **8 capas reais dos livros** (`/sdcard/Books/*.jpg`) e **6 screenshots reais dos jogos** (`/sdcard/ROMs/*.png`), carregadas com `BitmapFactory.inSampleSize` + `RGB_565` em `BookRepository.java`.
- **Ícones personalizados e cards aprimorados**: desenhados ícones vetoriais multicamada exclusivos em `MainActivity.java` (tela/play para YouTube, claquete de cinema para Vídeos, livro aberto 3D com marcador dourado para Biblioteca e gamepad retrô com botões coloridos para Jogos Retrô), além de capas reais em *Continuar Lendo*, *Prateleira de Livros*, *Jogos Prontos* e *Biblioteca Completa*.

### Refinamento Etapa 5.2 — App Próprio "Vídeos Kids" Integrado (`KidsTubeActivity.java`, APK `41 KB`)
- **Diagnóstico de clientes de terceiros**: `BraveNewPipeLegacy` e `NewPipe Legacy` falham com `HTTP 403` devido à exigência atual de PO-Token do YouTube em streams diretos, e o `SmartTube` fecha ao tentar decodificar vídeo no hardware OMAP4 (Android 4.4.4). Os 3 APKs foram desinstalados para liberar espaço.
- **Solução nativa própria (`KidsTubeActivity.java`)**:
  - Implementado `Tls12SocketFactory` para habilitar **TLS 1.2** nativamente no Android 4.4.4.
  - Busca direta em tempo real na API do YouTube (`youtubei/v1/search`) com **7 categorias infantis de 1 toque** (*Peppa Pig*, *Mundo Bita*, *Galinha Pintadinha*, *Patrulha Canina*, *Bluey*, *Turma da Mônica*, *Desenhos*) e barra de pesquisa própria.
  - Grade de 3 colunas em modo imersivo com miniaturas reais (`i.ytimg.com`), título, canal e badge de duração.
  - Reprodução via player limpo do Chrome Custom Tab (imune a bloqueios PO-Token/403 e com decodificação H.264 estável no OMAP4), retornando em 1 toque para a grade de vídeos.
- Capturado print ao vivo em `screenshots/depois/04-videos-kids-proprio.png`.

### Refinamento Etapa 5.3 — Leitor em Livro Aberto Paginado (Sem Rolagem) + 4 Livros Ilustrados para 2 Anos
- **Leitor Paginado com Efeito de Folhear (`ReaderActivity.java`)**:
  - Removida completamente a rolagem vertical (`ScrollView`): o leitor agora exibe um **livro aberto de 2 páginas** com sombra de lombada central, bordas arredondadas e animação lateral ao virar a página (por **deslize horizontal**, **toque nas bordas esquerda/direita** ou pelos botões `← Página Anterior` / `Próxima Página →`).
  - Para obras literárias de texto, o texto de cada capítulo é paginado dinamicamente via `StaticLayout` para caber 100% visível em cada folha (recalculando automaticamente ao mudar `A-`/`A+`).
  - Para livros infantis ilustrados, exibe a **ilustração grande à esquerda** e o **texto grande centralizado à direita**.
- **4 Livros Infantis Ilustrados (24 ilustrações originais para 2 anos)**:
  - Criado o gerador [`scripts/generate_kids_books.py`](scripts/generate_kids_books.py) e instalados em `/sdcard/Books/` e `/sdcard/Books/img/`:
    - *Os Animais da Fazenda* (6 páginas ilustradas com sons dos animais)
    - *Cores do Mundo* (6 páginas ilustradas com cores vivas e formas amigáveis)
    - *Os Três Porquinhos* (6 páginas ilustradas)
    - *A Viagem do Trenzinho* (6 páginas ilustradas)
  - Total no tablet: **12 livros completos** (4 infantis ilustrados no topo + 8 clássicos em português).
- Capturados novos prints finais:
  - `screenshots/depois/01-modo-viagem-home.png`
  - `screenshots/depois/03-leitor-ilustrado.png`
  - `screenshots/depois/05-leitor-paginado.png`

### Refinamento Etapa 5.4 — Player de Vídeo Nativo Embutido + Meus Vídeos Offline + Downloader `yt-dlp`
- **Player Nativo Embutido (`VideoPlayerActivity.java`, APK `45 KB`)**:
  - Reprodução 100% nativa em tela cheia (*Immersive Sticky*) usando decodificação H.264 por hardware do OMAP4 (`VideoView`), sem abrir Galeria nem navegador.
  - HUD com auto-ocultação (4,5s), controles rápidos de **Brilho (`☀-`/`☀+`)**, **Volume (`Vol-`/`Vol+`)**, **Retroceder/Avançar 15s**, barra de progresso arrastável e **Trava Infantil (`🔒 Travar`)** que mantém o vídeo rodando sem interrupções exigindo toque longo de 3s para destravar.
- **Grade Nativa de Vídeos Offline (`VideosActivity.java`)**:
  - Lista automaticamente vídeos em `/sdcard/Movies/` com miniaturas geradas via `ThumbnailUtils`, abrindo direto no `VideoPlayerActivity`.
- **Modo Embed Limpo no `KidsTubeActivity.java`**:
  - Vídeos online agora abrem em `https://www.youtube.com/embed/<videoId>?autoplay=1&rel=0&playsinline=1` (sem comentários nem barra lateral).
- **Script PC para baixar desenhos offline (`scripts/download_kids_videos.sh`)**:
  - Baixa vídeos/playlists do YouTube via `yt-dlp` já no perfil **MP4 720p H.264 + AAC** compatível com o OMAP4 e envia automaticamente para `/sdcard/Movies/` via ADB.
- Validado ao vivo com `Animais_da_Fazenda_Animado.mp4` (`720p H.264 Baseline + AAC`) e capturados prints:
  - `screenshots/depois/06-meus-videos-offline.png`
  - `screenshots/depois/07-player-nativo.png`

### Refinamento Etapa 5.5 — Acervo Offline (BabyBus + Pica-Pau), Correção de Travamento e Nova Home em 2 Linhas
- **Acervo offline de desenhos (~2h37 em MP4 H.264 + AAC em `/sdcard/Movies/`)**:
  - 5 episódios de **BabyBus em português** (*A Água Acabou*, *Cinco Super Carros*, *Canção do ABC*, *A Máquina Está Quebrada*, *Super Policiais*) + 45 min de **Pica-Pau Clássico em português** (`11,1 GB` ainda livres em `/data`).
- **Correção definitiva de travamento / tela preta (cold start em `872 ms`)**:
  - Identificado via `kill -3` stack trace bloqueio do `mediaserver` no `AudioService` (resolvido reiniciando `mediaserver`).
  - Movida a geração de miniaturas de vídeos (`ThumbnailUtils`) para thread assíncrona com cache em memória (`VIDEO_THUMB_CACHE`) em `MainActivity` e `VideosActivity`.
  - Otimizada leitura de metadados em `BookRepository.readBookMetaFast()` para ler apenas o cabeçalho de 1 KB + cache em memória (em vez de parsear 2,4 MB de JSON na UI thread).
- **Nova organização da Home (`MainActivity.java`)**:
  - **Linha Superior**: 4 capas grandes de **Livros em Destaque** (com selo de progresso real).
  - **Linha Inferior**: 4 **Vídeos Locais Prontos** com miniaturas reais de BabyBus e Pica-Pau abrindo direto no Player Nativo.
- Atualizado print final em `screenshots/depois/01-modo-viagem-home.png`.

### Refinamento Etapa 5.6 — Gibis Reais Oficiais em Folha Dupla (Turma da Mônica, Ziraldo e Ser Amigo da Água)
- **Conversor de PDFs Ilustrados (`scripts/import_illustrated_pdfs.py`)**:
  - Baixados 3 gibis oficiais gratuitos (distribuição gratuita / Turminha do MPF) e convertidas **61 páginas reais em JPEG otimizado** para o leitor nativo:
    - **Turma da Mônica — Gibi Oficial** (Mauricio de Sousa / MPF — `20 páginas reais`)
    - **Ser Amigo da Água** (Turminha do MPF — `20 páginas reais`)
    - **O Olho do Consumidor** (Ziraldo — `21 páginas reais`)
  - Total no tablet: **15 livros/gibis** (3 gibis oficiais + 4 livros infantis ilustrados + 8 clássicos em português).
- **Modo Gibi em Folha Dupla (`ReaderActivity.java`, APK `49 KB`)**:
  - Exibe **2 páginas ilustradas reais lado a lado** com lombada central e folheamento de 2 em 2 páginas por deslize ou toque nas bordas (`596 ms` de abertura).
- **Correção definitiva de ANR no `onResume()`**:
  - Removida a chamada síncrona ao `AudioManager.getStreamVolume()` em `MainActivity.onResume()` (abertura confirmada em **`575 ms`**).
- Capturado print do gibi aberto em `screenshots/depois/08-gibi-turma-da-monica.png` e atualizada `screenshots/depois/01-modo-viagem-home.png`.

### Refinamento Etapa 5.7 — Modo Vertical nos Gibis (`📱 Girar`), Miniaturas Estáticas e 20 Livros/Gibis do Usuário Comprimidos
- **Leitura Vertical em 1 Página Gigante (`ReaderActivity.java`)**:
  - Adicionado botão **`📱 Girar`** na barra superior do leitor alternando instantaneamente entre **Horizontal (2 páginas lado a lado)** e **Vertical (1 página inteira ocupando `1200x1920`)**, sem perder a página atual (`configChanges="orientation|screenSize"`).
- **Miniaturas Estáticas para Vídeos (`MainActivity.java`)**:
  - Geradas e enviadas miniaturas `.jpg` estáticas para todos os vídeos em `/sdcard/Movies/`, evitando locks do `mediaserver` ao abrir o launcher.
  - Re-codificado `BabyBus_-_Cancao_do_ABC.mp4` em `848x480 Constrained Baseline + faststart` para compatibilidade OMAP4.
- **Mais 3 Gibis Oficiais Gratuitos + 20 Livros/Gibis do Usuário (`scripts/process_user_livros.py`)**:
  - Adicionados mais 3 gibis da Turminha do MPF (*Aventura nos Trilhos*, *Direitos das Crianças — Ziraldo*, *SaferDicas em Quadrinhos*).
  - Processados e comprimidos todos os **20 PDFs** adicionados pelo usuário em `Livros/` — redução de **`167,2 MB` → `45,2 MB` (`73%` de economia)**:
    - **16 livros ilustrados e gibis** (Turma da Mônica, Mafalda, Menino Maluquinho, Sesinho, *A Galinha que Sabia Ler*, *Papai Noel Existe*, *Os Presentes do Rato Noé*, etc.) convertidos em páginas JPEG otimizadas para abrir direto no leitor em modo Horizontal/Vertical.
    - **4 livros longos** (*O Pequeno Príncipe*, *Alice no País das Maravilhas*, *100 Histórias Infantis*, *A Arte da Guerra*) comprimidos via Ghostscript (`-dPDFSETTINGS=/ebook`).
  - Total no tablet: **34 livros/gibis interativos** (`.book.json`) + **4 PDFs longos comprimidos** + **6 jogos retrô** + **6 desenhos offline (~2h37)**, com **`11,1 GB` ainda livres** em `/data`.

### Refinamento Etapa 5.8 — Biblioteca Estilo Kindle (Grade 3x por Linha + Categorias) e Correção do *Canção do ABC*
- **Biblioteca Estilo Kindle (`LibraryActivity.java`)**:
  - Reorganizada com abas de filtro (**Todos**, **Gibis & HQs**, **Infantil Ilustrado**, **Literatura & Clássicos**) e grade visual de **3 capas grandes por linha** com selo e barra de progresso de leitura.
  - Removida a seção separada *"Meus PDFs e Textos"*, integrando os livros em PDF diretamente dentro de suas respectivas categorias.
  - Atualizado print em `screenshots/depois/02-biblioteca.png`.
- **Substituição e validação de `BabyBus_-_Cancao_do_ABC.mp4`**:
  - Substituído no tablet pela versão `640x360 Constrained Baseline + faststart` e validada abertura direta no `VideoPlayerActivity` em **`1,36s`** (`Status: ok`, sem travamentos ou tela preta).


### Refinamento Etapa 5.9 — Redesign Visual da Home, Biblioteca 2:3, YouTube Embed Limpo + Proxy Local e Novos Episódios (Pica-Pau 1999 & BabyBus PT)
- **YouTube Embed Limpo + Suporte Opcional a Proxy Local (`KidsTubeActivity.java` + `VideoPlayerActivity.java`)**:
  - Migrado o player para o endpoint limpo `https://www.youtube-nocookie.com/embed/{videoId}?autoplay=1&fs=1&rel=0&modestbranding=1&iv_load_policy=3&controls=1&playsinline=1`, com Chrome Custom Tabs configurado com `ENABLE_URLBAR_HIDING=true`, `TITLE_VISIBILITY=0`, cores escuras (`#0B0F17`) e sem animações pesadas de transição.
  - Adicionado filtro automático na busca `youtubei/v1/search` para ignorar transmissões ao vivo, estreias e vídeos restritos sem duração normal.
  - Adicionada opção **Proxy** (`SharedPreferences`, desativada por padrão) para apontar para um servidor local `yt-dlp` (`/stream?id={videoId}`) e reproduzir diretamente no `VideoPlayerActivity` nativo fullscreen, com fallback instantâneo para o embed quando indisponível.
- **Redesign Visual da Home (`MainActivity.java` + `UiIcons.java`)**:
  - **Vídeos Locais Prontos**: exibem miniaturas `.jpg` reais carregadas de forma assíncrona (`BitmapFactory.inSampleSize` + `RGB_565` + cache em memória) e badge discreto de duração no canto inferior direito.
  - **Limpeza de textos técnicos**: removidos o subtítulo de topo, o rodapé de brilho/debug e sufixos como `MPF (Gratuito)`; card de jogos atualizado para *"6 jogos clássicos"*; barra de status substituída por ícones vetoriais/Canvas de Wi-Fi e bateria ao lado do relógio.
  - **Cards principais suavizados**: gradientes escuros ricos com borda iluminada de `1.5dp` na cor temática de cada categoria e ícones vetoriais ampliados (`84dp`) centralizados.
  - **Progresso limpo nas capas**: pílulas verdes flutuantes substituídas por barra fina de `3dp` rente à borda inferior de cada capa.
- **Biblioteca Vertical `2:3` e Controles em Ícones (`LibraryActivity.java`, `ReaderActivity.java`, `VideoPlayerActivity.java`)**:
  - Biblioteca atualizada para grade de **5 colunas verticais (`2:3`)** com `FIT_CENTER`, exibindo 100% das capas dos gibis/livros sem cortes e barra fina de progresso na base.
  - Botões de texto `☀-`, `☀+`, `Vol-`, `Vol+` substituídos por ícones Canvas (`UiIcons.createControlIconButton`) em todas as telas.
  - Suporte a fonte arredondada em `assets/fonts/rounded.ttf` (com fallback seguro para `sans-serif-medium`), cantos consistentes (`16dp`) e painéis `#161D29` com borda sutil `1dp` `#26FFFFFF`.
- **Novos Episódios Offline em Português (`/sdcard/Movies/`)**:
  - Adicionados com miniaturas `.jpg` estáticas: *Pica-Pau 1999 — Volta à Escola* (`20:55`), *BabyBus — Meus Amigãos Dinossauros* (`17:03`) e *BabyBus — Super Carro VS T-Rex* (`21 min`), totalizando **9 desenhos offline** no tablet.
- **Validação em Dispositivo (`53 KB` APK)**:
  - Compilado com `launcher/build.sh`, instalado via `adb install -r` e validado com novas screenshots em `screenshots/01-modo-viagem-home.png`, `screenshots/02-biblioteca.png` e `screenshots/04-videos-kids-proprio.png`.

### Refinamento Etapa 5.10 — Vetores de Sol/Lua e Armazenamento, Turma da Mônica, Horário de Brasília, Jogos Retrô em 1 Toque e Publicação no GitHub
- **Vetor de Sol/Lua e Medidor de Armazenamento (`UiIcons.java` + `MainActivity.java`)**:
  - Substituído o texto de saudação no topo esquerdo pelo vetor Canvas dinâmico `AmbientTimeIconView` (Sol nascente / Sol / Lua crescente).
  - Adicionado `StorageBarView` discreto no rodapé esquerdo exibindo barra de uso e espaço livre/ocupado (`/data`).
- **Correção do YouTube no Chrome 81 (`KidsTubeActivity.java`)**:
  - Identificado que o Chrome 81 (KitKat) exibe tela preta no bundle JS moderno de `/embed/`; migrado para `m.youtube.com/watch?v={id}&app=m` em Chrome Custom Tab escuro (`#0B0F17`) mantendo o suporte opcional ao Proxy Local (`yt-dlp`).
- **4 Vídeos Oficiais da Turma da Mônica (`/sdcard/Movies/`)**:
  - Adicionados *O Corpo Fala* (`07:16`), *Vida de Gente Grande* (`07:00`), *Perdidos no Meio do Nada* (`07:01`) e *Cine Gibi 1 — O Filme Completo* (`1:11:49`) com miniaturas `.jpg` estáticas (total de **14 desenhos offline**).
- **Horário de Brasília-DF Corrigido**:
  - Aplicado `America/Fortaleza` (UTC-3 fixo, contornando o antigo Horário de Verão na `tzdata` de 2014) via `service call alarm 3` + sincronização exata do relógio.
- **Jogos Retrô Funcionais a 60 FPS + Tela Visual `GamesActivity.java`**:
  - Substituídos os cores incompatíveis (`__FD_SET_chk`) pelos cores ARMv7 compilados para KitKat (`2021-09-26`: *Gambatte*, *mGBA*, *Genesis Plus GX*).
  - Adicionados **9 novos jogos retrô open-source** (corrida, plataforma e ação para GBA/Mega Drive, total de **15 jogos**) com capas `.png` e abertura direta em 1 toque via `GamesActivity.java` (`screenshots/depois/06-jogos-retro.png`).
- **Sincronização de Livros do Google Drive (`scripts/sync_drive_books.py`)**:
  - Deduplicação, compressão em lote via Ghostscript e extração automática de capas `.jpg` para exibição nativa na grade `2:3` da Biblioteca (com nova aba **Ciência & Filosofia**).
