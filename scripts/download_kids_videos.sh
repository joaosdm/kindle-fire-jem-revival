#!/usr/bin/env bash
# Baixa vídeos ou playlists do YouTube em MP4 720p H.264 + AAC (100% compatível
# com decodificação por hardware do Kindle Fire HD 8.9 / OMAP4) e envia para
# /sdcard/Movies/ via ADB para reprodução 100% offline no Player Nativo!
#
# Uso:
#   ./scripts/download_kids_videos.sh "https://www.youtube.com/watch?v=..."
#   ./scripts/download_kids_videos.sh "ytsearch3:peppa pig portugues episodio"

set -euo pipefail

if [ $# -lt 1 ]; then
  echo "Uso: $0 <URL_DO_YOUTUBE_OU_BUSCA> [ADB_SERIAL]"
  echo "Exemplo: $0 'https://www.youtube.com/watch?v=VIDEO_ID'"
  echo "Exemplo: $0 'ytsearch3:mundo bita musica infantil'"
  exit 1
fi

TARGET="$1"
ADB_SERIAL="${2:-192.168.1.9:5555}"
OUT_DIR="$(cd "$(dirname "$0")/.." && pwd)/backup/videos"
mkdir -p "$OUT_DIR"

YTDLP="$HOME/.local/bin/yt-dlp"
[ -x "$YTDLP" ] || YTDLP="yt-dlp"

echo ">>> Baixando em MP4 720p H.264 + AAC (perfil compatível OMAP4)..."
"$YTDLP" \
  --ffmpeg-location "$(dirname "$(which ffmpeg)")" \
  -f "bestvideo[vcodec^=avc1][height<=720][fps<=30]+bestaudio[acodec^=mp4a]/best[ext=mp4][height<=720]/best[ext=mp4]" \
  --merge-output-format mp4 \
  --restrict-filenames \
  --max-filesize 250M \
  -o "$OUT_DIR/%(title).60s.%(ext)s" \
  "$TARGET"

echo ">>> Enviando vídeos para /sdcard/Movies/ no tablet ($ADB_SERIAL)..."
adb -s "$ADB_SERIAL" shell "mkdir -p /sdcard/Movies"
for f in "$OUT_DIR"/*.mp4; do
  [ -f "$f" ] || continue
  echo "  -> $(basename "$f")"
  adb -s "$ADB_SERIAL" push "$f" /sdcard/Movies/
done

echo ">>> Concluído! Abra 'Meus Vídeos' no tablet para assistir 100% offline no Player Nativo."
