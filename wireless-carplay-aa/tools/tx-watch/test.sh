#!/bin/sh
# Exercises the real Bridge watch tail with a recording Android Handler.
set -e
cd "$(dirname "$0")"
SDK=${HMGAPI_SDK:?set HMGAPI_SDK to the unpacked mod SDK}
if [ -z "${ANDROID_JAR:-}" ]; then
    ANDROID_JAR=$(find "${ANDROID_HOME:?set ANDROID_HOME or ANDROID_JAR}/platforms" -name android.jar | sort | tail -1)
fi
[ -f "$ANDROID_JAR" ] || { echo "no Android platform android.jar"; exit 1; }
CP=$(mktemp -d); trap 'rm -rf "$CP"' EXIT
LIB="$ANDROID_JAR:$SDK/lib/hmgapi-runtime.jar:$SDK/lib/hmgapi-runtime-stubs.jar"
JAVA=../../src/hmgapi/mods/wireless/dipo
javac --release 8 -Xlint:-options -nowarn -cp "$LIB" -d "$CP" $(find stubs test ../../stubs -name '*.java') \
    "$JAVA/Bridge.java" "$JAVA/CpTx.java" "$JAVA/Reattach.java" "$JAVA/RgWatch.java"
java -cp "$CP:$LIB" hmgapi.mods.wireless.dipo.TxWatchTest
