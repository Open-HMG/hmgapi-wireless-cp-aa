#!/usr/bin/env python3
"""Public, dependency-free checks; no manufacturer bytes are needed."""
from pathlib import Path
import hashlib
import struct

root = Path(__file__).resolve().parents[2]
def lines(name):
    return [x.split() for x in (root / 'recipes' / name).read_text().splitlines()
            if x and not x.startswith('#')]
new = lines('aa-tbt-c4fbccdf.recipe')
old = lines('aa-tbt-48ee793a.recipe')
code = bytearray.fromhex(next(x[2] for x in new if x[0] == 'segment'))
reference = bytearray.fromhex(next(x[2] for x in old if x[0] == 'segment'))
# the shared parser, with the string cut at +0x17a fixed (tools/aa-text)
assert hashlib.sha256(reference).hexdigest() == 'c2c4be0939099d55183d268f1ba776afb47597942aff2a7f3d987dffe51b253f'
assert len(code) == len(reference) == 5546
assert code[:0x40] == reference[:0x40] and code[0x54:] == reference[0x54:]
imports = [0xaaf11, 0xaae5b, 0xaa005, 0xa820d, 0xbe581]
assert [(int(x[1], 0), int(x[2], 0), int(x[3], 0)) for x in new if x[0] == 'rel32'] == [(0x40 + 4*k, 0x40, target) for k, target in enumerate(imports)]
for k, target in enumerate(imports):
    assert struct.unpack_from('<i', code, 0x40 + k*4)[0] + 0x1c4160 == target
assert [x for x in new if x[0] == 'patch'] == [['patch', '0xb8702', '06'], ['patch', '0x144eda', '03']]
assert [x for x in new if x[0] == 'branch'] == [['branch', '0xbe57c', '0x0']]
assert len([x for x in new if x[0] == 'verify']) == 8
for x in new:
    if x[0] in ('patch', 'branch'):
        off = int(x[1], 0)
        size = 4 if x[0] == 'branch' else len(bytes.fromhex(x[2]))
        assert any(int(v[1], 0) <= off and off+size <= int(v[1], 0)+int(v[2], 0) for v in new if v[0] == 'verify')
print('Korean EV6 recipe: inherited parser, five relocated imports, three guarded writes verified')
