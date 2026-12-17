# More cars (setups added from stock files)

Setups added for every build HMG-API has a map for, where the mod's 41 hook points are in
the map and its native recipes fit the build's libraries. Built from stock files of each
firmware. Checked off the car only (`test.sh` on each build's stock files for one product
per distinct `featurexml.cfg`: apply, the expected result, a byte-for-byte restore; and
`sitefind.py fits` for every recipe against the build's own libraries). No car has confirmed
wireless CarPlay, Android Auto or turn-by-turn on these builds yet.

| Cars | Region | Firmware | Patch set | Recipes that fit | Off on this build |
| --- | --- | --- | --- | --- | --- |
| Tucson (and Hybrid, Plug-in Hybrid), Santa Cruz, Palisade 2023, Kona Electric 2022-23, Kona N, Elantra N, Venue (34 products) | CAN, USA | 260903 | `lx2pe` | AA TBT, CarPlay audio, CarPlay core, identification | - |
| G70 (2 products) | CAN, USA | 260903 | `genesis` | CarPlay audio, CarPlay core, identification | Android Auto turn-by-turn extras (its library changed) |
| G70 2025-26 (2 products) | CAN, USA | 260903 | `genesis_se` | AA TBT, CarPlay audio, CarPlay core, identification | - |
| Elantra N (6 products) | CAN, USA | 260903 | `cn7npe_us` | AA TBT, CarPlay audio, CarPlay core, identification | - |
| K5, Sorento, Stinger, Soul, Seltos 2021, Niro 2020-22, Cadenza, Telluride 2020-21 (48 products) | CAN, USA | 260903 | `kmc / kmc_ca` | AA TBT, CarPlay audio, CarPlay core, identification | - |
| Sportage (and Hybrid, Plug-in Hybrid), Carnival, Forte, Soul, Seltos 2024, Telluride 2023, Niro 2023 (26 products) | CAN, USA | 260903 | `nq5 / kia_ca` | AA TBT, CarPlay audio, CarPlay core, identification | - |
| Niro 2025-26 (EV, Hybrid, Plug-in Hybrid) (6 products) | CAN, USA | 261020 | `sg225` | AA TBT, CarPlay audio, CarPlay core, identification | - |
| Avante, Sonata, Grandeur, Santa Fe, Palisade, Ioniq, Kona, Veloster N, Venue (27 products) | KOR | 260902 | `hmc_kr` | AA TBT, CarPlay audio, CarPlay core, identification | - |
| Tucson, Palisade, Staria, Casper, Venue, Avante N, Kona N, Porter II EV (14 products) | KOR | 260902 | `nx4_kr` | AA TBT, CarPlay audio, CarPlay core, identification | - |
| Ioniq 5 (1 product) | KOR | 260902 | `neev_kr` | AA TBT, CarPlay audio, CarPlay core, identification | - |
| K3, K8, Carnival, Sportage, Niro, Mohave, Seltos, Ray, Bongo III EV (19 products) | KOR | 260902 | `bdpe_kr` | AA TBT, CarPlay audio, CarPlay core, identification | - |
| G70 (1 product) | KOR | 260902 | `genesis` | AA TBT, CarPlay audio, CarPlay core, identification | - |
| G70 (1 product) | BRA | 260415 | `genesis` | AA TBT, CarPlay audio, CarPlay core, identification | - |
| G70 (1 product) | MES | 260326 | `genesis` | CarPlay audio, CarPlay core, audio converter, identification | Android Auto turn-by-turn extras (its library changed) |
| G70 (1 product) | USA | 260507 | `genesis` | AA TBT, CarPlay audio, CarPlay core, audio converter, identification | - |
| Creta, Kona Electric, Palisade (5 products) | BRA | 260415 | `hmc_br` | CarPlay audio, CarPlay core, identification | Android Auto turn-by-turn extras (its library changed) |
| Hyundai Palisade (1 product) | USA | 260507 | `lx2pe` | AA TBT, CarPlay audio, CarPlay core, audio converter, identification | - |
| Creta Electric, Alcazar, Tucson, Verna, Exter, i20 (V102) (6 products) | IND | 260430 | `hmc_in` | AA TBT, CarPlay audio, CarPlay core, audio converter, identification | - |
| Creta, Tucson, Venue, Verna, Exter, i20 (V010) (7 products) | IND | 260430 | `hmc_in` | CarPlay audio, CarPlay core, audio converter, identification | Android Auto turn-by-turn extras (its library changed) |
| Sportage (and Hybrid, Plug-in Hybrid), Forte, Carnival 2022, Niro Hybrid and Plug-in Hybrid, Soul, Seltos 2024 (9 products) | USA | 260507 | `nq5` | AA TBT, CarPlay audio, CarPlay core, audio converter, identification | - |
| Carnival (1 product) | USA | 260507 | `nq5` | AA TBT, CarPlay audio, CarPlay core, audio converter, identification | - |
| Telluride (1 product) | USA | 260507 | `nq5` | AA TBT, CarPlay audio, CarPlay core, audio converter, identification | - |
| Niro EV (1 product) | USA | 260507 | `nq5` | AA TBT, CarPlay audio, CarPlay core, audio converter, identification | - |

Where a build has no stock hotspot feature file (the Korean builds among them), HMG-API adds its
own for this mod, as on the Korean Kia build; `test.sh` checks it on every build above.
On the US Kia 260903 builds the US products were there already; the Canadian ones are new.
Where Android Auto turn-by-turn is off, no Android Auto recipe fits that build's library, so its
turn-by-turn extras aren't patched there; the rest of the mod's parts are as on the other builds.
How the unit reports the missing recipe hasn't been checked on a car.
