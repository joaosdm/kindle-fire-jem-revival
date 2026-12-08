#!/usr/bin/env bash
set -euo pipefail

DIR="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
BT="$SDK/build-tools/34.0.0"
PLATFORM="$SDK/platforms/android-34/android.jar"

BUILD="$DIR/build"
rm -rf "$BUILD"
mkdir -p "$BUILD/gen" "$BUILD/obj" "$BUILD/dex"

# 1. Gerar R.java e recursos empacotados (inclui assets/ se existir)
ASSETS_ARGS=()
if [ -d "$DIR/assets" ]; then
  ASSETS_ARGS=(-A "$DIR/assets")
fi

"$BT/aapt" package -f -m \
  -J "$BUILD/gen" \
  -M "$DIR/AndroidManifest.xml" \
  -S "$DIR/res" \
  "${ASSETS_ARGS[@]}" \
  -I "$PLATFORM" \
  -F "$BUILD/unaligned.apk"

# 2. Compilar Java (estritamente compativel com Java 7 / Dalvik / API 19)
javac --release 8 -g:none -encoding UTF-8 \
  -classpath "$PLATFORM" \
  -d "$BUILD/obj" \
  "$BUILD/gen/com/projeto/carlauncher/R.java" \
  "$DIR/src/com/projeto/carlauncher/UiIcons.java" \
  "$DIR/src/com/projeto/carlauncher/BookRepository.java" \
  "$DIR/src/com/projeto/carlauncher/KidsTubeActivity.java" \
  "$DIR/src/com/projeto/carlauncher/VideosActivity.java" \
  "$DIR/src/com/projeto/carlauncher/VideoPlayerActivity.java" \
  "$DIR/src/com/projeto/carlauncher/GamesActivity.java" \
  "$DIR/src/com/projeto/carlauncher/MainActivity.java" \
  "$DIR/src/com/projeto/carlauncher/LibraryActivity.java" \
  "$DIR/src/com/projeto/carlauncher/ReaderActivity.java"

# 3. Converter bytecode para DEX (min-api 19)
mapfile -t CLASSES < <(find "$BUILD/obj" -name '*.class')
"$BT/d8" --release --min-api 19 --lib "$PLATFORM" \
  --output "$BUILD/dex" \
  "${CLASSES[@]}"

# 4. Adicionar classes.dex ao APK
(cd "$BUILD/dex" && "$BT/aapt" add "$BUILD/unaligned.apk" classes.dex)

# 5. Alinhar
"$BT/zipalign" -f 4 "$BUILD/unaligned.apk" "$BUILD/aligned.apk"

# 6. Gerar chave debug se nao existir e assinar (v1 JAR signing para Android 4.4)
KEYSTORE="$DIR/debug.keystore"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -v -keystore "$KEYSTORE" \
    -storepass android -alias androiddebugkey -keypass android \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US"
fi

"$BT/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-pass pass:android \
  --ks-key-alias androiddebugkey \
  --key-pass pass:android \
  --v1-signing-enabled true \
  --v2-signing-enabled false \
  --out "$BUILD/CarLauncher.apk" \
  "$BUILD/aligned.apk"

echo "APK pronto em: $BUILD/CarLauncher.apk"
