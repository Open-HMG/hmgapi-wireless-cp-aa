@ recipes/carplay-audio-formats.recipe: the wrapper at 0x8a32 (56 bytes) around
@ TccCarPlayAudioFeatures_GetSupportedOutputFormats (r0 stream type, r2 transport).
@ It returns the stock mask with:
@   music on the main stream (type 100, stock mask 2048): PCM 48000/16/2 on any transport,
@     AAC-LC 48000 on Wi-Fi (transport 1)
@   the main stream's other types: Opus 16/24/48 kHz on Wi-Fi
@   the alt stream (type 101): Opus 48 kHz on Wi-Fi
@ and a zero mask as it is. Masks are AirPlay's audio format bits.
@ test_wrap.py checks that this assembles to the recipe's bytes.
.syntax unified
.thumb
.section .wrap, "ax", %progbits
.global wrap
.thumb_func
wrap:
    push    {r4, r5, r6, lr}
    mov     r4, r0                      @ stream type
    subs    r6, r2, #1                  @ 0 on Wi-Fi
    bl      GetSupportedOutputFormats   @ r0-r3 passed on as they came
    cbz     r0, done
    cmp     r4, #100
    bne     alt
    cmp.w   r0, #2048
    bne     mainother
    orr     r0, r0, #0x8000             @ PCM 48000/16/2, any transport
    cbnz    r6, done
    orr     r0, r0, #0x800000           @ AAC-LC 48000, Wi-Fi only
    b       done
mainother:
    cbnz    r6, done
    orr     r0, r0, #0x70000000         @ Opus 16/24/48 kHz, Wi-Fi only
    b       done
alt:
    cmp     r4, #101
    bne     done
    cbnz    r6, done
    orr     r0, r0, #0x40000000         @ Opus 48 kHz, Wi-Fi only
done:
    movs    r1, #0
    pop     {r4, r5, r6, pc}
