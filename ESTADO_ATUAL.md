# Estado Atual do Dispositivo (Baseline — Antes)

Registro técnico coletado diretamente via ADB (`192.168.1.9:5555`) em **2026-12-07** antes de qualquer modificação.

## 1. Identificação e Hardware

| Item | Valor observado |
| --- | --- |
| **Modelo** | `Amazon Jem` (`Amazon_Jem` — Kindle Fire HD 8.9" 2ª geração) |
| **Codinome / Placa** | `jem` / `bowser` |
| **SoC / Plataforma** | TI OMAP4 (`omap4`), arquitetura `armeabi-v7a` (`ARMv7 Processor rev 10`) |
| **CPU** | Dual-core (`cpu0`, `cpu1`) — frequências: `396.8`, `800`, `1100`, `1300`, `1500` MHz (`interactive`) |
| **Memória RAM** | `804448 kB` (~785 MB) |
| **Swap / ZRAM** | `/dev/block/zram0` de `131068 kB` (128 MB), `vm.swappiness = 60` |
| **Tela** | `1200x1920` (240 dpi) |

## 2. Sistema Operacional

| Item | Valor observado |
| --- | --- |
| **ROM** | LineageOS / CM11 `11-20200527-UNOFFICIAL-jem` |
| **Build** | `lineage_jem-userdebug 4.4.4 KTU84Q 731d2d52fc test-keys` |
| **Android / API** | Android `4.4.4` (SDK `19`) |
| **Kernel** | `Linux localhost 3.0.72+ #1 SMP PREEMPT Wed May 27 20:26:53 UTC 2020 armv7l` |
| **Root** | Ativo (`/system/bin/su`) |

## 3. Armazenamento (`df`)

| Ponto de montagem | Tamanho | Usado | Livre |
| --- | --- | --- | --- |
| `/system` | `872.1M` | `432.7M` | `439.3M` |
| `/data` (`/mnt/shell/emulated`) | `13.0G` | `1.4G` | `11.6G` |
| `/cache` | `639.8M` | `11.2M` | `628.5M` |
| `/efs` | `15.7M` | `4.4M` | `11.4M` |

## 4. Uso de Memória RAM (`dumpsys meminfo`)

Resumo reportado pelo sistema:
- **Total RAM**: `804.448 kB` (~785 MB)
- **Used RAM**: `424.450 kB` (`396.902 kB` used PSS + `4.008 kB` buffers + `144 kB` shmem + `23.396 kB` slab)
- **Free RAM**: `415.098 kB` (`214.106 kB` cached PSS + `149.368 kB` cached + `51.624 kB` free)
- **ZRAM**: `5.064 kB` físicos usados para `17.992 kB` em swap (de `131.068 kB` disponíveis)

### Principais consumidores de memória (PSS)

| Processo | PSS | Observação |
| --- | --- | --- |
| `com.google.android.gms` | `59.520 kB` | Google Play Services |
| `com.cyanogenmod.trebuchet` | `58.656 kB` | Launcher padrão |
| `com.android.systemui` | `57.271 kB` | Interface do sistema |
| `com.android.settings` | `55.182 kB` | Configurações |
| `com.android.vending` | `52.201 kB` | Google Play Store |
| `com.google.android.gms.persistent` | `49.503 kB` | Google Play Services (persistente) |
| `surfaceflinger` | `40.618 kB` | Compositor gráfico |
| `system` | `35.870 kB` | `system_server` |
| `com.google.process.gapps` | `26.623 kB` | Serviços Google |
| `com.android.vending:background` | `26.317 kB` | Play Store (segundo plano) |
| `com.android.inputmethod.latin` | `25.747 kB` | Teclado AOSP |
| `com.google.android.gms.unstable` | `24.308 kB` | Google Play Services |
| `com.android.phone` | `19.811 kB` | Telefonia (tablet não possui modem celular) |

> **Diagnóstico principal**: O conjunto **GApps** (`gms`, `vending`, `gapps`, `partnersetup`, `setupwizard`, `location`) consome cerca de **~245 MB de RAM** em segundo plano (~31% da RAM total), seguido por serviços de telefonia e extras do CyanogenMod sem utilidade nesse aparelho.

## 5. Pacotes Instalados (Total: 85 pacotes)

### Aplicativos de usuário (`pm list packages -3`)
- `com.android.chrome`
- `com.rizwan.simplepdfreader2018`

### Aplicativos de sistema (`pm list packages -s`)
<details>
<summary>Lista completa dos 83 pacotes de sistema</summary>

- `android`
- `com.andrew.apollo`
- `com.android.backupconfirm`
- `com.android.bluetooth`
- `com.android.browser`
- `com.android.calculator2`
- `com.android.calendar`
- `com.android.camera2`
- `com.android.certinstaller`
- `com.android.contacts`
- `com.android.defcontainer`
- `com.android.deskclock`
- `com.android.development`
- `com.android.documentsui`
- `com.android.dreams.basic`
- `com.android.dreams.phototable`
- `com.android.email`
- `com.android.exchange`
- `com.android.externalstorage`
- `com.android.galaxy4`
- `com.android.gallery3d`
- `com.android.htmlviewer`
- `com.android.inputdevices`
- `com.android.inputmethod.latin`
- `com.android.keychain`
- `com.android.keyguard`
- `com.android.location.fused`
- `com.android.magicsmoke`
- `com.android.musicvis`
- `com.android.noisefield`
- `com.android.onetimeinitializer`
- `com.android.packageinstaller`
- `com.android.pacprocessor`
- `com.android.phasebeam`
- `com.android.phone`
- `com.android.printspooler`
- `com.android.providers.calendar`
- `com.android.providers.contacts`
- `com.android.providers.downloads`
- `com.android.providers.downloads.ui`
- `com.android.providers.media`
- `com.android.providers.settings`
- `com.android.providers.telephony`
- `com.android.providers.userdictionary`
- `com.android.proxyhandler`
- `com.android.settings`
- `com.android.sharedstoragebackup`
- `com.android.shell`
- `com.android.smspush`
- `com.android.soundrecorder`
- `com.android.systemui`
- `com.android.vending`
- `com.android.videoeditor`
- `com.android.vpndialogs`
- `com.android.wallpaper`
- `com.android.wallpaper.holospiral`
- `com.android.wallpaper.livepicker`
- `com.android.wallpapercropper`
- `com.bel.android.dspmanager`
- `com.cyanogenmod.account`
- `com.cyanogenmod.filemanager`
- `com.cyanogenmod.lockclock`
- `com.cyanogenmod.trebuchet`
- `com.cyanogenmod.updater`
- `com.cyanogenmod.wallpapers`
- `com.google.android.backuptransport`
- `com.google.android.feedback`
- `com.google.android.gms`
- `com.google.android.gsf`
- `com.google.android.gsf.login`
- `com.google.android.onetimeinitializer`
- `com.google.android.partnersetup`
- `com.google.android.setupwizard`
- `com.google.android.syncadapters.calendar`
- `com.google.android.syncadapters.contacts`
- `com.svox.pico`
- `jackpal.androidterm`
- `org.codeaurora.bluetooth`
- `org.cyanogenmod.launcher.home`
- `org.cyanogenmod.theme.chooser`
- `org.cyanogenmod.themes.provider`
- `org.cyanogenmod.voiceplus`
- `org.cyanogenmod.wallpapers.photophase`

</details>

## 6. Capturas de Tela (*Antes*)

- [`screenshots/antes/01-tela-inicial.png`](screenshots/antes/01-tela-inicial.png) — Tela ativa no momento da primeira conexão
- [`screenshots/antes/02-home-launcher.png`](screenshots/antes/02-home-launcher.png) — Launcher padrão (`Trebuchet`)
- [`screenshots/antes/03-sobre-tablet.png`](screenshots/antes/03-sobre-tablet.png) — Tela *Sobre o tablet* nas Configurações
- [`screenshots/antes/04-servicos-em-execucao.png`](screenshots/antes/04-servicos-em-execucao.png) — Tela de Serviços/Configurações
