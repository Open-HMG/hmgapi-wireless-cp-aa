#!/usr/bin/env python3
"""Assemble output_wrap.s at 0x8a32 and compare it with the audio recipe's bytes there."""
from pathlib import Path
import os, re, subprocess, tempfile

HERE=Path(__file__).resolve().parent
CLANG=os.environ.get('CLANG','clang'); LLD=os.environ.get('LLD','ld.lld')
OBJCOPY=os.environ.get('OBJCOPY','llvm-objcopy')
AT=0x8a32
# TccCarPlayAudioFeatures_GetSupportedOutputFormats in the stock library's symbol table (0x3b75: Thumb)
TARGET=0x3b74
STUB='''.syntax unified
.thumb
.section .target, "ax", %progbits
.global GetSupportedOutputFormats
.type GetSupportedOutputFormats, %function
.thumb_func
GetSupportedOutputFormats:
    bx lr
'''
with tempfile.TemporaryDirectory() as d:
    d=Path(d); elf=d/'wrap.elf'; out=d/'wrap.bin'
    (d/'target.s').write_text(STUB)
    for s,o in ((HERE/'output_wrap.s',d/'wrap.o'),(d/'target.s',d/'target.o')):
        subprocess.run([CLANG,'--target=armv7-none-eabi','-mthumb','-c',s,'-o',o],check=True)
    subprocess.run([LLD,'--image-base=0','--section-start=.wrap=%#x'%AT,'--section-start=.target=%#x'%TARGET,
                    '-e','wrap','-o',elf,d/'wrap.o',d/'target.o'],check=True)
    subprocess.run([OBJCOPY,'--dump-section','.wrap='+str(out),elf],check=True)
    recipe=(HERE.parents[1]/'recipes/carplay-audio-formats.recipe').read_text()
    m=re.search(r'^patch (0x[0-9a-f]+) ([0-9a-f]+)$',recipe.split('verify 0x89d0',1)[1],re.M)
    cave_at,cave=int(m.group(1),16),bytes.fromhex(m.group(2))
    got=out.read_bytes()
    want=cave[AT-cave_at:AT-cave_at+len(got)]
    if len(got)!=56 or got!=want:raise SystemExit('wrapper differs from its ARM source:\n  source %s\n  recipe %s'%(got.hex(),want.hex()))
    print('PASS the wrapper at %#x is byte-for-byte its ARM source (%d bytes)'%(AT,len(got)))
