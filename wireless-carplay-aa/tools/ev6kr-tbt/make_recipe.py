"""Build the Android Auto turn-by-turn recipe for the Korean EV6 stock library.

The parser payload is the aa-tbt-48ee793a segment, byte for byte, except for its
five relative import words (segment offsets 0x40..0x53). Only the addresses below are
specific to this library (CVEV.KOR.0000.V039.001.260902, MD5 c4fbccdf...). Every address
is checked against the stock file before the recipe is written: dynamic symbols where the
library has them, exact instruction bytes otherwise.

usage: make_recipe.py <stock libautoreceiver_infobank.so> <aa-tbt-48ee793a.recipe> <out.recipe>
"""
import hashlib
import struct
import sys

from elftools.elf.elffile import ELFFile

STOCK_MD5 = "c4fbccdf63f7d823f24010afec43c937"
SEGMENT_AT = 0x1C4120          # preferred address; the runtime may relocate it
IMPORT_BASE = 0x40             # the import words are relative to segment + 0x40

# Dynamic symbols (Thumb addresses, bit 0 set).
SYMBOLS = {
    "send_version_request": "_ZN10Controller18sendVersionRequestEv",
    "route_message": "_ZN24NavigationStatusEndpoint12routeMessageEhtRK10shared_ptrI8IoBufferE",
    "handle_status": "_ZN24NavigationStatusEndpoint22handleNavigationStatusERK16NavigationStatus",
    "next_turn_thunk": "_ZThn16_N25NavigationStatusCallbacks26navigationNextTurnCallbackERKSsiiS1_ii",
    "distance_thunk": "_ZThn16_N25NavigationStatusCallbacks34navigationNextTurnDistanceCallbackEiii45NavigationNextTurnDistanceEvent_DistanceUnits",
    "distance_callback": "_ZN25NavigationStatusCallbacks34navigationNextTurnDistanceCallbackEiii45NavigationNextTurnDistanceEvent_DistanceUnits",
    "string_assign": "_ZNSs9_M_assignEPKcS0_",
}
EXPECT = {
    "send_version_request": 0xB86F1,
    "route_message": 0xBE495,
    "handle_status": 0xBE3C9,
    "next_turn_thunk": 0xAAF11,
    "distance_thunk": 0xAAE5B,
    "distance_callback": 0xAAE29,
    "string_assign": 0xAA005,
}
# No symbol: the STLport string destructor helper handleNavigationNextTurnEvent calls.
STRING_DTOR = 0xA820C
STRING_DTOR_BYTES = bytes.fromhex("4369834205d023b101681846c91afef78dbc7047")

VERSION_PATCH = 0xB8702        # "movs r6, #4": the minor version in the version request
FALLBACK = 0xBE57C             # "mvn r4, #0xfc": routeMessage's unknown-message result
ENUM_WINDOW_MD5 = "b592607417b47a302e9bc87e4b5d9e09"   # same 33 bytes in every upstream build
ENUM_PATCHED_MD5 = "2aebea2543d3884a6d9b0430849a58ec"


def md5(b):
    return hashlib.md5(b).hexdigest()


def main():
    stock_path, upstream_path, out_path = sys.argv[1:4]
    data = open(stock_path, "rb").read()
    assert md5(data) == STOCK_MD5, "not the expected stock library"

    elf = ELFFile(open(stock_path, "rb"))
    load = [s for s in elf.iter_segments() if s["p_type"] == "PT_LOAD"]
    assert load[0]["p_offset"] == 0 and load[0]["p_vaddr"] == 0, "text is not mapped 1:1"
    image_end = max(s["p_vaddr"] + s["p_memsz"] for s in load)
    assert SEGMENT_AT >= (image_end + 0xFFF) & ~0xFFF, "segment address is inside the image"
    syms = {s.name: s["st_value"] for s in elf.get_section_by_name(".dynsym").iter_symbols()}
    addr = {}
    for key, name in SYMBOLS.items():
        addr[key] = syms[name]
        assert addr[key] == EXPECT[key], (key, hex(addr[key]))

    # Exact instruction bytes at the three write sites and the helper without a symbol.
    assert data[VERSION_PATCH:VERSION_PATCH + 2] == bytes.fromhex("0426"), "version immediate"
    assert VERSION_PATCH == (addr["send_version_request"] & ~1) + 0x12
    assert data[FALLBACK:FALLBACK + 4] == bytes.fromhex("6ff0fc04"), "fallback instruction"
    assert FALLBACK == (addr["route_message"] & ~1) + 0xE8
    assert data[STRING_DTOR:STRING_DTOR + len(STRING_DTOR_BYTES)] == STRING_DTOR_BYTES, "string destructor"
    hits = [o for o in range(0x140000, 0x150000) if md5(data[o:o + 33]) == ENUM_WINDOW_MD5]
    assert len(hits) == 1, hits
    enum_window = hits[0]
    enum_patch = enum_window + 16
    assert data[enum_patch] == 0x02, "enum bound"

    imports = [addr["next_turn_thunk"], addr["distance_thunk"], addr["string_assign"],
               STRING_DTOR | 1, (FALLBACK + 4) | 1]

    upstream = None
    for line in open(upstream_path, encoding="utf-8"):
        p = line.split()
        if p and p[0] == "segment":
            assert int(p[1], 0) == SEGMENT_AT
            upstream = bytearray.fromhex(p[2])
    assert upstream is not None and len(upstream) == 5546
    assert hashlib.sha256(upstream).hexdigest() == \
        "c2c4be0939099d55183d268f1ba776afb47597942aff2a7f3d987dffe51b253f", "unexpected upstream segment"
    code = bytearray(upstream)
    for k, target in enumerate(imports):
        struct.pack_into("<i", code, IMPORT_BASE + 4 * k, target - (SEGMENT_AT + IMPORT_BASE))

    def window(off, size, patch=None):
        stock = data[off:off + size]
        if patch is None:
            return "verify %#x %d %s %s" % (off, size, md5(stock), md5(stock))
        if patch == "-":
            return "verify %#x %d %s -" % (off, size, md5(stock))
        patched = bytearray(stock)
        patched[patch[0] - off] = patch[1]
        return "verify %#x %d %s %s" % (off, size, md5(stock), md5(bytes(patched)))

    callbacks = addr["distance_callback"] & ~1
    handlers = addr["handle_status"] & ~1
    route = addr["route_message"] & ~1
    lines = [
        "# Android Auto TBT for CVEV.KOR.0000.V039.001.260902 (Korean EV6); memory only.",
        "# Stock MD5 %s. Built by make_recipe.py." % STOCK_MD5,
        "# Reuses the upstream aa-tbt-48ee793a navigation parser; only its five import slots change.",
        "id aa-tbt-c4fbccdf",
        "file /system/lib/libautoreceiver_infobank.so",
        window(VERSION_PATCH - 16, 33, (VERSION_PATCH, 0x06)),
        window(FALLBACK - 16, 36, "-"),
        window(enum_window, 33, (enum_patch, 0x03)),
        window(callbacks, 240),                 # the three callbacks and their thunks
        window(STRING_DTOR, len(STRING_DTOR_BYTES)),
        window(addr["string_assign"] & ~1, 80),
        window(handlers, route - handlers),     # the stock handlers (callback ABI)
        window(route, 60),                      # routeMessage's entry (register roles)
        "segment %#x %s" % (SEGMENT_AT, code.hex()),
    ]
    lines += ["rel32 %#x %#x %#x" % (IMPORT_BASE + 4 * k, IMPORT_BASE, t) for k, t in enumerate(imports)]
    lines += [
        "patch %#x 06" % VERSION_PATCH,
        "branch %#x 0x0" % FALLBACK,
        "patch %#x 03" % enum_patch,
    ]
    # The enum validator's window must hash like every upstream build's, before and after.
    assert lines[7].split()[3] == ENUM_WINDOW_MD5 and lines[7].split()[4] == ENUM_PATCHED_MD5
    with open(out_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines) + "\n")
    for line in lines:
        print(line[:110] + ("..." if len(line) > 110 else ""))


main()
