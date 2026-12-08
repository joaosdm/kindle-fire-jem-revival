# Revida do Kindle Fire HD 8.9" (`Amazon Jem`) — Central Offline de Viagem

> **Como um tablet de 2012 com 785 MB de RAM e Android 4.4.4 KitKat foi completamente revivido** — saindo de um sistema travado (~47 MB de RAM livre) para uma central offline moderna, fluida e ultraleve (`~301 MB` livres) com **livros ilustrados, gibis, desenhos offline, YouTube Kids e jogos retrô a 60 FPS**.

![Nova Home — Modo Viagem](screenshots/depois/01-modo-viagem-home.png)

---

## O Desafio: Hardware de 2012 no Mundo de 2026

| Característica | Especificação |
|---|---|
| **Modelo** | Amazon Kindle Fire HD 8.9" 2ª Geração (`Amazon_Jem` / `jem`, 2012) |
| **Processador / GPU** | TI OMAP 4470 Dual-Core ARMv7 @ 1.5 GHz • PowerVR SGX544 (OpenGL ES 2.0) |
| **Memória RAM** | **785 MB** (`804.448 kB`) |
| **Tela** | 8.9" IPS `1920 × 1200` (240 dpi, paisagem) |
| **Sistema** | LineageOS 11 (Android 4.4.4 KitKat — API 19) com Root |
| **Objetivo** | Tablet de entretenimento para viagens de carro (100% funcional offline, simples para crianças, zero travamentos) |

---

## Antes vs. Depois

| Métrica | Antes (Original) | Depois (Revivido) |
|---|---|---|
| **RAM livre em repouso** | `~47 MB` | **`~301 MB`** (`+540%`) |
| **Pacotes de bloatware / GApps / telefonia** | `42` ativos consumindo `~245 MB` | **`0` ativos** (desativados com segurança + backup completo) |
| **ZRAM / Swappiness** | `128 MB` | **`256 MB` + `swappiness=85` + LMK customizado** (`init.d/99tuning`) |
| **Certificados SSL / TLS** | Expirados (Let's Encrypt falhando) | **ISRG Root X1/X2 instalados + TLS 1.2 nativo** |
| **Launcher** | Trebuchet padrão travando | **Launcher nativo Java de `57 KB`** (zero AndroidX, zero dependências) |
| **Horário (Brasil)** | Errado (`-02` pelo antigo Horário de Verão na `tzdata` de 2014) | **Brasília-DF exato (`America/Fortaleza` / UTC-3 fixo)** |
| **Jogos Retrô** | RetroArch sem abrir cores modernos (`__FD_SET_chk`) | **Cores KitKat (`2021-09-26`) + tela visual em 1 toque a 60 FPS** |

### Comparativo Visual

| Estado Inicial (*Antes*) | Resultado Final (*Depois*) |
|---|---|
| ![Home Antes](screenshots/antes/02-home-launcher.png) | ![Home Depois](screenshots/depois/01-modo-viagem-home.png) |

| Biblioteca `2:3` (5 colunas, capas inteiras) | Jogos Retrô (1 toque direto no jogo) |
|---|---|
| ![Biblioteca](screenshots/depois/02-biblioteca.png) | ![Jogos Retrô](screenshots/depois/06-jogos-retro.png) |

| Leitor de Gibis em Folha Dupla / Vertical | Vídeos Kids (busca nativa TLS 1.2) |
|---|---|
| ![Gibi Turma da Mônica](screenshots/depois/08-gibi-turma-da-monica.png) | ![Vídeos Kids](screenshots/depois/04-videos-kids-proprio.png) |

---

## O Que Foi Feito (Passo a Passo da Revida)

### 1. Backup Completo de Segurança
- Backup via `dd` e `tar` de `boot.img`, `recovery.img`, `/system` e lista completa de pacotes em `/sdcard/backup/` antes de qualquer modificação.

### 2. Limpeza de Sistema & Tuning de Kernel (`scripts/99tuning`)
- Desativação segura via `pm disable` de **42 pacotes** desnecessários para um tablet Wi-Fi (GApps/Play Services, telefonia, SMS, apps obsoletos do CyanogenMod).
- Script persistente `/system/etc/init.d/99tuning`: ZRAM `256 MB`, `vm.swappiness=85`, `vfs_cache_pressure=100`, Low Memory Killer (`minfree`) otimizado e ADB via Wi-Fi (`5555`).
- Instalação dos certificados raiz modernos **ISRG Root X1 e X2** em `/system/etc/security/cacerts/` para restaurar HTTPS moderno no KitKat.
- Correção do fuso horário para **`America/Fortaleza`** (UTC-3 fixo), contornando o antigo Horário de Verão embutido na `tzdata` de 2014.

### 3. Launcher Nativo Ultraleve (`launcher/` — APK de `57 KB`)
Construído **100% em Java puro sobre o Android SDK API 19** (sem AndroidX, sem Gradle pesado, sem bibliotecas externas, sem classes anônimas para compatibilidade com `d8 --min-api 19`):
- **`MainActivity.java` + `UiIcons.java`**:
  - Vetor Canvas dinâmico de **Sol / Amanhecer / Lua** no topo esquerdo conforme o horário do dia.
  - Ícones Canvas de **Brilho**, **Volume**, **Wi-Fi**, **Bateria** e um **medidor discreto de armazenamento** (`GB livres • GB usados`).
  - 4 cards principais suavizados com gradientes escuros e borda iluminada (`1.5dp`) + vitrine de **Livros em Destaque** (com barra fina de progresso de `3dp`) e **Vídeos Locais Prontos** (miniaturas `.jpg` assíncronas com `RGB_565` + duração).
  - **Trava Infantil** (segurar 3 segundos para destravar) e acesso protegido (toque longo) a Arquivos e Configurações.
- **`LibraryActivity.java` + `ReaderActivity.java`**:
  - Biblioteca organizada por abas (**Todos**, **Gibis & HQs**, **Infantil Ilustrado**, **Literatura & Clássicos**, **Ciência & Filosofia**) em grade vertical **`2:3` de 5 colunas** com capas reais sem cortes.
  - Leitor nativo em **modo livro aberto (folha dupla)** sem scroll, folheamento por deslize/toque, 4 temas (*Sépia, Papel, Noturno, AMOLED*) e botão **`📱 Girar`** para ler gibis em tela cheia vertical (`1200×1920`).
- **`VideosActivity.java` + `VideoPlayerActivity.java`**:
  - Player H.264 nativo em tela cheia imersiva com **Trava Infantil** transparente, controles por ícones Canvas e suporte a arquivos locais ou streams HTTP.
- **`KidsTubeActivity.java`**:
  - Busca nativa no YouTube via `youtubei/v1/search` sobre **TLS 1.2**, filtrando lives/estreias, abrindo no Chrome Custom Tab escuro (`#0B0F17`) e com suporte opcional a **Proxy Local (`yt-dlp`)** para player nativo fullscreen.
- **`GamesActivity.java`**:
  - Grade visual de 4 colunas com capas `.png`, filtros por console (**Mega Drive / GBA / GBC**) e **abertura direta em 1 toque** no RetroArch (`RetroActivityFuture`) com o core KitKat exato já carregado.

### 4. Solução de Problemas Clássicos do Android 4.4.4 KitKat
- **ANR / Tela preta no `mediaserver` (OMAP4)**: miniaturas `.jpg` estáticas ao lado dos `.mp4` e remoção de chamadas síncronas ao `AudioManager` no `onResume()`.
- **Cores modernos do RetroArch falhando com `dlopen: cannot locate symbol "__FD_SET_chk"`**: substituição pelos cores oficiais ARMv7 compilados para KitKat (`2021-09-26`: *Gambatte*, *mGBA* e *Genesis Plus GX*).
- **Vídeos travando no OMAP4**: conversão automática para **MP4 H.264 (Baseline/Main até 480p/720p) + AAC + `faststart`**.
- **Compressão de livros/gibis**: conversão de gibis em JPEG otimizado e compressão de PDFs via Ghostscript (`-dPDFSETTINGS=/ebook`) com extração automática da capa (`.jpg`).

---

## Estrutura do Repositório

- [`launcher/`](launcher/) — Código-fonte Java do launcher nativo (`MainActivity`, `LibraryActivity`, `ReaderActivity`, `VideosActivity`, `VideoPlayerActivity`, `KidsTubeActivity`, `GamesActivity`, `BookRepository`, `UiIcons`) e script de build [`launcher/build.sh`](launcher/build.sh).
- [`scripts/99tuning`](scripts/99tuning) — Tuning persistente `init.d` (ZRAM 256 MB, LMK, swappiness, ADB TCP).
- [`scripts/fetch_books.py`](scripts/fetch_books.py) — Importador de livros de domínio público (Project Gutenberg PT).
- [`scripts/generate_kids_books.py`](scripts/generate_kids_books.py) — Gerador de livros infantis ilustrados para 2+ anos.
- [`scripts/import_illustrated_pdfs.py`](scripts/import_illustrated_pdfs.py) — Conversor de gibis/PDFs ilustrados em livros paginados para o leitor nativo.
- [`scripts/sync_drive_books.py`](scripts/sync_drive_books.py) — Sincronização, deduplicação, compressão (Ghostscript) e extração de capas de livros do Google Drive.
- [`scripts/download_kids_videos.sh`](scripts/download_kids_videos.sh) — Download de desenhos em H.264 compatível com OMAP4 via `yt-dlp`.
- [`ESTADO_ATUAL.md`](ESTADO_ATUAL.md) — Diagnóstico completo de hardware, partições, RAM e pacotes do estado inicial.
- [`CHANGELOG.md`](CHANGELOG.md) — Diário técnico cronológico de todas as etapas.
- [`screenshots/`](screenshots/) — Capturas reais de tela (*antes* e *depois*).

---

## Como Compilar e Instalar o Launcher

Requisitos: Android SDK (`build-tools/34.0.0`, `platforms/android-34`), OpenJDK e `adb`.

```bash
./launcher/build.sh
adb install -r launcher/build/CarLauncher.apk
```
