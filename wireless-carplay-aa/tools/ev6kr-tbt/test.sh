#!/bin/sh
# Public structural check; private-stock integration is explicitly opt-in.
set -eu
HERE=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
python3 "$HERE/check.py"
if [ -z "${KOR_STOCK_LIBRARY:-}" ]; then
    echo 'Korean EV6 private-stock ARM and MemRecipe checks skipped (set KOR_STOCK_LIBRARY)'
    exit 0
fi
: "${HMGAPI_SDK:?set HMGAPI_SDK to the released mod SDK}"
[ -f "$KOR_STOCK_LIBRARY" ] || { echo 'KOR_STOCK_LIBRARY does not exist' >&2; exit 1; }
RECIPE=$HERE/../../recipes/aa-tbt-c4fbccdf.recipe
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
# the recipe is what make_recipe.py builds from this library and the shared parser
python3 "$HERE/make_recipe.py" "$KOR_STOCK_LIBRARY" "$HERE/../../recipes/aa-tbt-48ee793a.recipe" "$TMP/built.recipe" > /dev/null
grep -v '^#' "$RECIPE" > "$TMP/a"; grep -v '^#' "$TMP/built.recipe" > "$TMP/b"
cmp -s "$TMP/a" "$TMP/b" || { echo 'aa-tbt-c4fbccdf.recipe is not what make_recipe.py builds' >&2; exit 1; }
# the CEEV MemRecipe test and ARM scenarios, with this library's addresses
sed -e 's/CeevRecipeTest/KorRecipeTest/g' -e 's/dbfe7bd2e36152a50f97fed612cf6326/c4fbccdf63f7d823f24010afec43c937/' \
    -e 's/exact CEEV library required/exact Korean EV6 library required/' -e 's/textEnd = 0x1a60d4L/textEnd = 0x1a610cL/' \
    -e 's/0xb3e9a/0xb8702/g' -e 's/0xb3e98/0xb8700/g' -e 's/0x144eba/0x144eda/g' -e 's/0xb7f38/0xbe57c/g' -e 's/0xb7f3c/0xbe580/g' \
    -e 's/CEEV SDK MemRecipe/Korean EV6 SDK MemRecipe/' "$HERE/../ceev-tbt/CeevRecipeTest.java" > "$TMP/KorRecipeTest.java"
if grep -q -E '0xb3e|0xb7f|dbfe7bd2|1a60d4' "$TMP/KorRecipeTest.java"; then echo 'CeevRecipeTest.java changed: update the addresses here' >&2; exit 1; fi
javac -cp "$HMGAPI_SDK/lib/hmgapi-engine.jar" -d "$TMP" "$TMP/KorRecipeTest.java"
java -cp "$TMP:$HMGAPI_SDK/lib/hmgapi-engine.jar" KorRecipeTest "$KOR_STOCK_LIBRARY" "$RECIPE"
python3 "$HERE/make_emulator.py" "$HERE/../ceev-tbt/emulate.py" "$TMP/emulate_kor.py" > /dev/null
cp "$HERE/test_string_free.py" "$TMP/"
KOR_RECIPE=$RECIPE python3 "$TMP/emulate_kor.py"
KOR_RECIPE=$RECIPE python3 "$TMP/test_string_free.py"
