#!/usr/bin/env bash
# Monta a página de teste do iPhone em iphone/site/teste.
# Copia o código do Android para build/ (nunca o altera), junta as peças da web e compila.
set -euo pipefail
aqui="$(cd "$(dirname "$0")" && pwd)"; raiz="$(cd "$aqui/../.." && pwd)"
obra="$aqui/build/obra"; site="$raiz/iphone/site/teste"
fonte="$obra/app/src/webMain"
rm -rf "$fonte"; mkdir -p "$fonte/kotlin/android" "$fonte/kotlin/web" "$fonte/resources" "$obra/gradle/wrapper"

copiar() { [ -f "$raiz/$1" ] || { echo "PAROU: o arquivo $1 do Android não existe mais" >&2; exit 1; }; cp "$raiz/$1" "$fonte/$2"; }
modelo=core/model/src/main/kotlin/app/meraki/core/model
desenho=designsystem/src/main/java/app/meraki/designsystem
for f in "$raiz/$modelo"/*.kt; do copiar "$modelo/$(basename "$f")" kotlin/android/; done
copiar "$modelo/sound/Sound.kt" kotlin/android/
for f in "$raiz/$desenho"/*.kt; do copiar "$desenho/$(basename "$f")" "kotlin/android/D$(basename "$f")"; done
copiar app/src/main/java/app/meraki/ui/art/Looks.kt kotlin/android/
copiar app/src/test/java/app/meraki/ui/SampleData.kt kotlin/android/   # dados inventados
for f in "$raiz"/designsystem/src/main/res/font/*.ttf; do cp "$f" "$fonte/resources/"; done

cp "$aqui"/src/kotlin/*.kt "$fonte/kotlin/web/"
cp "$aqui"/*.kts "$aqui/gradle.properties" "$obra/"; cp "$aqui/app/build.gradle.kts" "$obra/app/"
cp "$raiz/gradlew" "$obra/"; cp "$raiz"/gradle/wrapper/* "$obra/gradle/wrapper/"

(cd "$obra" && ./gradlew :app:jsBrowserDistribution :app:wasmJsBrowserDistribution --console=plain -q)

rm -rf "$site"; mkdir -p "$site"
cp "$aqui"/src/resources/* "$site/"
for t in js wasmJs; do
  de="$obra/app/build/dist/$t/productionExecutable"; para="$site/$t"; mkdir -p "$para"
  cp "$de/app.js" "$para/"; cp "$de"/[0-9a-f]*.wasm "$para/"
done
mkdir -p "$site/letras"; cp "$fonte"/resources/*.ttf "$site/letras/"
python3 "$aqui/fechar.py" "$site"
