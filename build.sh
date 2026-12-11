#!/usr/bin/env bash
# Builds and signs bar-search.apk with the plain Android SDK tools (no Gradle).
set -euo pipefail
cd "$(dirname "$0")"

BUILD_TOOLS_VERSION="${BUILD_TOOLS_VERSION:-35.0.0}"
PLATFORM_VERSION="${PLATFORM_VERSION:-36}"
VERSION_CODE="${VERSION_CODE:-1}"
VERSION_NAME="${VERSION_NAME:-1.0}"

fail() {
    echo "Error: $1" >&2
    exit 1
}

# Windows paths need converting when running under Git Bash.
unix_path() {
    if command -v cygpath >/dev/null; then cygpath -u "$1"; else echo "$1"; fi
}

find_sdk() {
    local candidate

    for candidate in "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}" "${LOCALAPPDATA:-}/Android/Sdk" \
        "$HOME/Library/Android/sdk" "$HOME/Android/Sdk"; do
        [ -n "$candidate" ] || continue
        candidate="$(unix_path "$candidate")"
        [ -d "$candidate/platforms" ] && { echo "$candidate"; return; }
    done

    fail "Android SDK not found. Set ANDROID_HOME and try again."
}

# Finds a program in a directory, whatever extension the platform gives it.
tool() {
    local extension

    for extension in "" .exe .bat; do
        [ -f "$1/$2$extension" ] && { echo "$1/$2$extension"; return; }
    done

    fail "$2 not found in $1."
}

command -v java >/dev/null || fail "Java not found. Install JDK 17 or newer."

SDK="$(find_sdk)"
TOOLS="$SDK/build-tools/$BUILD_TOOLS_VERSION"
ANDROID_JAR="$SDK/platforms/android-$PLATFORM_VERSION/android.jar"
JDK="$(unix_path "$(java -XshowSettings:properties -version 2>&1 | sed -n 's/^ *java\.home = //p' | tr -d '\r')")/bin"

[ -d "$TOOLS" ] || fail "Build tools $BUILD_TOOLS_VERSION are not installed."
[ -f "$ANDROID_JAR" ] || fail "Android platform $PLATFORM_VERSION is not installed."

AAPT2="$(tool "$TOOLS" aapt2)"
D8="$(tool "$TOOLS" d8)"
ZIPALIGN="$(tool "$TOOLS" zipalign)"
APKSIGNER="$(tool "$TOOLS" apksigner)"
JAVAC="$(tool "$JDK" javac)"
JAR="$(tool "$JDK" jar)"
KEYTOOL="$(tool "$JDK" keytool)"

rm -rf build && mkdir -p build/gen build/classes build/dex

"$AAPT2" compile --dir res -o build/res.zip
"$AAPT2" link -o build/unsigned.apk -I "$ANDROID_JAR" \
    --manifest AndroidManifest.xml --java build/gen \
    --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
    --min-sdk-version 30 --target-sdk-version 35 build/res.zip

"$JAVAC" -source 11 -target 11 -Xlint:-options -encoding UTF-8 \
    -classpath "$ANDROID_JAR" -d build/classes \
    $(find src build/gen -name '*.java')

"$D8" --release --min-api 30 --lib "$ANDROID_JAR" --output build/dex \
    $(find build/classes -name '*.class')

(cd build/dex && "$JAR" uf ../unsigned.apk classes.dex)

"$ZIPALIGN" -f -p 4 build/unsigned.apk build/aligned.apk

if [ ! -f debug.keystore ]; then
    "$KEYTOOL" -genkeypair -keystore debug.keystore -storepass android -keypass android \
        -alias barsearch -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=Bar Search"
fi

"$APKSIGNER" sign --ks debug.keystore --ks-pass pass:android \
    --out bar-search.apk build/aligned.apk

echo "Built bar-search.apk"
