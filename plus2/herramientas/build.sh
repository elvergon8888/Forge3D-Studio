#!/usr/bin/env bash
# Compila las clases Plus, aplica los ganchos, arma, alinea, firma y verifica.
set -euo pipefail
ROOT=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
BUILD="$ROOT/build"
DIST="$ROOT/dist"
BASE=${BASE_APK:-"$ROOT/base/Forge3DStudio_v2_2_plus2_SIN_FIRMAR.apk"}

for tool in java javac jar python3 d2j-dex2jar d2j-jar2dex d2j-dex2smali d2j-smali apksigner aapt2 keytool; do
  command -v "$tool" >/dev/null 2>&1 || { echo "Falta la herramienta: $tool" >&2; exit 1; }
done
[[ -f "$BASE" ]] || { echo "Falta el APK base: $BASE" >&2; exit 1; }

if [[ -z "${ANDROID_JAR:-}" ]]; then
  for candidate in \
    "${ANDROID_HOME:-}/platforms/android-35/android.jar" \
    "${ANDROID_SDK_ROOT:-}/platforms/android-35/android.jar" \
    "$HOME/nanotec/build/android.jar"; do
    if [[ -f "$candidate" ]]; then ANDROID_JAR=$candidate; break; fi
  done
fi
if [[ -z "${ANDROID_JAR:-}" || ! -f "${ANDROID_JAR:-}" ]]; then
  echo "Define ANDROID_JAR con la ruta de android.jar (API 35)." >&2
  exit 1
fi

if [[ -z "${KOTLIN_STDLIB_JAR:-}" ]]; then
  KOTLIN_STDLIB_JAR=$(find "$HOME/.gradle" -type f \
    -name 'kotlin-stdlib-[0-9]*.jar' -print 2>/dev/null | sort -V | tail -1 || true)
fi
if [[ -z "${KOTLIN_STDLIB_JAR:-}" || ! -f "${KOTLIN_STDLIB_JAR:-}" ]]; then
  echo "Define KOTLIN_STDLIB_JAR con la ruta de kotlin-stdlib.jar." >&2
  exit 1
fi

printf 'Base: %s\nAndroid: %s\nKotlin: %s\n' "$BASE" "$ANDROID_JAR" "$KOTLIN_STDLIB_JAR"
rm -rf "$BUILD/classes" "$BUILD/classpath" "$BUILD/base_dex" "$BUILD/assemble"
mkdir -p "$BUILD/classes" "$BUILD/classpath" "$BUILD/base_dex" "$DIST"
rm -f "$BUILD/classes4.dex" "$BUILD/classes6.dex" "$BUILD/classes7.dex" "$BUILD/plus.jar"

export BASE DEX_DIR="$BUILD/base_dex"
python3 - <<'PY'
import os, zipfile
from pathlib import Path
base = Path(os.environ['BASE'])
out = Path(os.environ['DEX_DIR'])
with zipfile.ZipFile(base) as z:
    for n in ('', '2', '3', '4', '5', '6'):
        name = f'classes{n}.dex'
        (out / name).write_bytes(z.read(name))
PY

CP=''
for n in 1 2 3 4 5 6; do
  dex=$n
  [[ $n == 1 ]] && dex=''
  d2j-dex2jar -f --skip-exceptions \
    -o "$BUILD/classpath/classes${n}.jar" "$BUILD/base_dex/classes${dex}.dex" \
    > "$BUILD/classpath/classes${n}.log" 2>&1
  CP+="$BUILD/classpath/classes${n}.jar:"
done
CP+="$ANDROID_JAR:$KOTLIN_STDLIB_JAR"

mapfile -t SOURCES < <(find "$ROOT/fuentes" -name '*.java' -type f | sort)
[[ ${#SOURCES[@]} -gt 0 ]] || { echo 'No hay fuentes Java' >&2; exit 1; }
javac --release 8 -nowarn -proc:none -Xlint:-options -encoding UTF-8 \
  -cp "$CP" -d "$BUILD/classes" "${SOURCES[@]}" 2> "$BUILD/javac.log" || {
    sed -n '1,160p' "$BUILD/javac.log" >&2; exit 1;
  }
(cd "$BUILD/classes" && jar cf "$BUILD/plus.jar" .)
d2j-jar2dex -f -o "$BUILD/classes7.dex" "$BUILD/plus.jar" > "$BUILD/jar2dex.log" 2>&1

# En la entrega de referencia classes7 debe reproducirse byte por byte.
export CLASSES7="$BUILD/classes7.dex"
python3 - <<'PY'
import hashlib, os, zipfile
from pathlib import Path
p = Path(os.environ['CLASSES7'])
built = p.read_bytes()
with zipfile.ZipFile(os.environ['BASE']) as z:
    reference = z.read('classes7.dex')
print('classes7.dex SHA-256:', hashlib.sha256(built).hexdigest())
if built == reference:
    print('VERIFICADO: classes7.dex coincide exactamente con la referencia.')
else:
    print('AVISO: classes7.dex difiere de la referencia; se validará su estructura.')
PY

python3 "$ROOT/herramientas/assemble.py" --base "$BASE" --classes7 "$BUILD/classes7.dex"
python3 "$ROOT/herramientas/verify_apk.py" --base "$BASE" \
  "$DIST/Forge3DStudio_v2_2_plus2_SIN_FIRMAR.apk" \
  "$DIST/Forge3DStudio_v2_2_plus2_debugfirmado.apk"
(cd "$DIST" && sha256sum Forge3DStudio_v2_2_plus2_*.apk > SHA256SUMS.txt)
printf '\nCompilación terminada. Artefactos:\n'
ls -lh "$DIST"
