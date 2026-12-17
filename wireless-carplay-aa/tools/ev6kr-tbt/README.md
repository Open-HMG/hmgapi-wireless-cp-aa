# Korean EV6 Android Auto navigation recipe

`aa-tbt-c4fbccdf.recipe` targets only the stock Android Auto library with MD5
`c4fbccdf63f7d823f24010afec43c937` (1,837,108 bytes), observed on
`CVEV.KOR.0000.V039.001.260902`. It patches process memory, not the library on disk.

On December 7, 2026, on one car with that firmware (HMG-API 1.1.0, NEMESIS 1.16.7), a
private build carrying this recipe connected wireless Android Auto and showed a Naver Map
turn on the head-up display. The mod's log from that session:

```
[wireless-carplay-aa] Android Auto: navigation callback received; cluster bridge created
[wireless-carplay-aa] AA turn: event 4 side 2 angle -1 number -1 -> type 67 dir 90
```

That was one turn event with the car parked, so distance countdown, later turns and road
names while driving are not observed yet. It is a reported result on one car.

**That build was not this branch as it is.** HMG-API 1.1.0's hook map for this car
(`maps/kia/ev6/kor/260902`) lacks four of the points this mod declares
(`btsettings.projection_helper.open_wireless_page`, `iap2.init_info.use_vehicle_information`,
`iap2.init_info.use_vehicle_status`, `dipo.carplay.disable_bluetooth`), and one declared
point missing from the map turns off all of a mod's hooks. The private build left those
four out of `hooks.points` and out of the code that hooks them. The car's own mapper finds
all of them (Car Report of the same day: 393 points found, 0 not found), so the map can
be completed in HMG-API; until then this mod's hooks stay off on this car.

## Derivation

The parser is the existing `aa-tbt-48ee793a.recipe` payload, byte for byte except for its
five relative import-table words, as for the CEEV port (`../ceev-tbt`). `make_recipe.py`
builds the recipe from the stock library and that payload, and checks every address
against the stock file first: dynamic symbols where the library has them, exact
instruction bytes otherwise.

| Address | Role and evidence |
| --- | --- |
| `0xb8702` | Minor-version immediate in `Controller::sendVersionRequest` (symbol at `0xb86f1`): 4 becomes 6. Message ID and major version are unchanged. |
| `0xbe57c` | Unknown-message fallback in `NavigationStatusEndpoint::routeMessage` (symbol at `0xbe495`), the `mvn r4, #0xfc` at +0xe8. The 60 bytes at the function's start have the same MD5 as on the CEEV library. |
| `0x144eda` | The folded enum validator (`RdsType_IsValid`), `cmp r0, #2` becomes `#3`, as on the other libraries. |
| `0xaaf11` | Thumb entry of the next-turn callback's this-adjusting thunk (symbol). |
| `0xaae5b` | The distance callback's thunk (symbol). |
| `0xaa005` | Thumb entry of `std::string::_M_assign` (symbol). |
| `0xa820d` | String destructor helper; no symbol, matched by its 20 instruction bytes. |
| `0xbe581` | Thumb return address after the fallback instruction. |

## Checks

`test.sh` runs `check.py` (no manufacturer bytes: the segment is the shared parser but for
the five import words, and every write is inside a verified window). With
`KOR_STOCK_LIBRARY` set to a private copy of the stock library and `HMGAPI_SDK` to the mod
SDK it also checks that the recipe is what `make_recipe.py` builds, and runs the CEEV
tests with this library's addresses: the SDK's `MemRecipe` applicator
(`../ceev-tbt/CeevRecipeTest.java`), the ARM scenarios (`../ceev-tbt/emulate.py`, through
`make_emulator.py`), and `test_string_free.py`.

`test_string_free.py` is new: the inherited scenarios pass even with a wrong string
destructor import, because a missing free changes no callback event. It counts the
library's allocator calls for a short and a long road name, on the stock legacy path
first and then on the recipe's path.

Needs `pyelftools`, `capstone` and `unicorn` for the private-stock part.
