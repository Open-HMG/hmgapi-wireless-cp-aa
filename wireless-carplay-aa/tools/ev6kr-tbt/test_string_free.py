"""Extra off-car check: the heap strings the recipe's parser makes are freed again.

The inherited scenarios (emulate_kor.py) pass even with a wrong string destructor import,
because a missing free changes no callback event. This test counts the library's allocator
calls while routing a message, once with a short name (fits the string's inline buffer) and
once with a long one (goes to the heap). The long name's extra allocations must be matched
by the same number of extra frees.

Absolute counts don't balance in the emulator: the library's static initializers never ran,
so the first parse allocates protobuf's default instances and keeps them. Hence the
short/long difference. The stock legacy path is the baseline: it uses the same destructor
helper, so the method is checked against stock code first.

Needs KOR_STOCK_LIBRARY and KOR_RECIPE, like emulate_kor.py.
"""
import emulate_kor as emu

ALLOC = {"_Znwj", "_Znaj", "malloc", "_ZNSt12__node_alloc11_M_allocateERj"}
FREE = {"_ZdlPv", "_ZdaPv", "free", "_ZNSt12__node_alloc13_M_deallocateEPvj"}


class Counting(emu.Machine):
    def __init__(self, *a, **k):
        self.allocs = self.frees = 0
        super().__init__(*a, **k)

    def hook(self, u, a, size, user):
        name = self.imports.get(a)
        if name in ALLOC:
            self.allocs += 1
        elif name in FREE:
            self.frees += 1
        return super().hook(u, a, size, user)


def count(patched, message_type, payload):
    m = Counting(patched=patched)
    result, events = m.route(message_type, payload)
    assert result == 0 and events, (result, events)
    return m.allocs, m.frees


def balanced(label, patched, message_type, make):
    short = count(patched, message_type, make(b"Elm"))
    extra = []
    for road in (("가" * 40).encode(), b"A" * 512, b"Turn right onto Teheran-ro"):
        long = count(patched, message_type, make(road))
        more_allocs, more_frees = long[0] - short[0], long[1] - short[1]
        assert more_allocs > 0, (label, "long name did not reach the heap: nothing measured")
        assert more_allocs == more_frees, (label, road[:12], "allocs +%d, frees +%d" % (more_allocs, more_frees))
        extra.append(more_allocs)
    return extra


def legacy(road):
    return emu.field(1, road) + emu.field(2, 2) + emu.field(3, 4) + emu.field(5, 0) + emu.field(6, 90)


def main():
    base = balanced("stock legacy 0x8004", False, 0x8004, legacy)
    new = balanced("recipe 0x8006", True, 0x8006, emu.notification)
    print("KOR EV6 string allocation balance: stock baseline %s, recipe %s extra allocations, all freed "
          "(off-car only)" % (base, new))


main()
