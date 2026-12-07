"""Derive the off-car ARM integration test for the Korean EV6 recipe.

Takes the CEEV test (../ceev-tbt/emulate.py, made for
the Canadian Ioniq 6 library) and swaps its library-specific constants for this library's.
Every replacement must match exactly once (or the stated count), so a change to
the test fails here instead of producing a test that silently checks the wrong thing.

usage: make_emulator.py <../ceev-tbt/emulate.py> <out emulate_kor.py>
"""
import sys

# (old text, new text, expected number of occurrences)
SWAPS = [
    ("os.environ['CEEV_STOCK_LIBRARY']", "os.environ['KOR_STOCK_LIBRARY']", 1),
    ("Path(__file__).resolve().parents[2]/'recipes/aa-tbt-dbfe7bd2.recipe'", "Path(os.environ['KOR_RECIPE'])", 1),
    ("dbfe7bd2e36152a50f97fed612cf6326", "c4fbccdf63f7d823f24010afec43c937", 1),
    # the function sendVersionRequest hands the six-byte request to
    ("a==0xb3dfc", "a==0xb8664", 1),
    # callback implementations: next turn, distance, status
    ("if a in [0xa7190,0xa7128,0xa7162]:", "if a in [0xaae90,0xaae28,0xaae62]:", 1),
    ("if a==0xa7190:", "if a==0xaae90:", 1),
    ("elif a==0xa7128:", "elif a==0xaae28:", 1),
    # the callback object's vtable slots: status, next turn, distance thunks
    ("self.w(0x420008,0xa7189,0xa7211,0xa715b)", "self.w(0x420008,0xaae89,0xaaf11,0xaae5b)", 1),
    # routeMessage and sendVersionRequest
    ("self.call(0xb7e50,", "self.call(0xbe494,", 1),
    ("machine.call(0xb3e88,", "machine.call(0xb86f0,", 1),
    ("'CEEV ARM integration:", "'KOR EV6 ARM integration:", 1),
]


def main():
    src = open(sys.argv[1], encoding="utf-8").read()
    for old, new, count in SWAPS:
        assert src.count(old) == count, (old, src.count(old))
        src = src.replace(old, new)
    for leftover in ("0xa71", "0xa72", "0xb3d", "0xb3e", "0xb7e", "0xb7f", "CEEV_"):
        assert leftover not in src, leftover
    with open(sys.argv[2], "w", encoding="utf-8", newline="\n") as f:
        f.write(src)
    print("wrote", sys.argv[2])


main()
