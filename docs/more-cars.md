# More cars (setups added from stock files)

Setups added for every build HMG-API has a map for, where the mod's 21 hook points are in
the map and its native recipes fit the build's libraries. Built from stock files of each
firmware. Checked off the car only (`test.sh` on each build's stock files for one product
per distinct `featurexml.cfg`: apply, the expected result, a byte-for-byte restore; and
`sitefind.py fits` for every recipe against the build's own libraries). No car has confirmed
wireless CarPlay or Android Auto on these builds yet.

With these, 52 of the 54 builds HMG-API has a map for are in the mod, none of them partial:
no part of the mod is off on any of them (the table's last column). Not yet: the Kia EV6 in Korea (260902) and India (260430), whose stock files haven't
been checked.

| Cars | Region | Firmware | Patch set | Recipes that fit | Off on this build |
| --- | --- | --- | --- | --- | --- |
| Tucson (and Hybrid, Plug-in Hybrid), Santa Cruz, Palisade 2023, Kona Electric 2022-23, Kona N, Elantra N, Venue (34 products) | CAN, USA | 260903 | `lx2pe` | CarPlay audio, CarPlay core, identification | - |
| G70 (2 products) | CAN, USA | 260903 | `genesis` | CarPlay audio, CarPlay core, identification | - |
| G70 2025-26 (2 products) | CAN, USA | 260903 | `genesis_se` | CarPlay audio, CarPlay core, identification | - |
| Elantra N (6 products) | CAN, USA | 260903 | `cn7npe_us` | CarPlay audio, CarPlay core, identification | - |
| K5, Sorento, Stinger, Soul, Seltos 2021, Niro 2020-22, Cadenza, Telluride 2020-21 (48 products) | CAN, USA | 260903 | `kmc / kmc_ca` | CarPlay audio, CarPlay core, identification | - |
| Sportage (and Hybrid, Plug-in Hybrid), Carnival, Forte, Soul, Seltos 2024, Telluride 2023, Niro 2023 (26 products) | CAN, USA | 260903 | `nq5 / kia_ca` | CarPlay audio, CarPlay core, identification | - |
| Niro 2025-26 (EV, Hybrid, Plug-in Hybrid) (6 products) | CAN, USA | 261020 | `sg225` | CarPlay audio, CarPlay core, identification | - |
| Avante, Sonata, Grandeur, Santa Fe, Palisade, Ioniq, Kona, Veloster N, Venue (27 products) | KOR | 260902 | `hmc_kr` | CarPlay audio, CarPlay core, identification | - |
| Tucson, Palisade, Staria, Casper, Venue, Avante N, Kona N, Porter II EV (14 products) | KOR | 260902 | `nx4_kr` | CarPlay audio, CarPlay core, identification | - |
| Ioniq 5 (1 product) | KOR | 260902 | `neev_kr` | CarPlay audio, CarPlay core, identification | - |
| K3, K8, Carnival, Sportage, Niro, Mohave, Seltos, Ray, Bongo III EV (19 products) | KOR | 260902 | `bdpe_kr` | CarPlay audio, CarPlay core, identification | - |
| G70 (1 product) | KOR | 260902 | `genesis` | CarPlay audio, CarPlay core, identification | - |
| G70 (1 product) | BRA | 260415 | `genesis` | CarPlay audio, CarPlay core, identification | - |
| G70 (1 product) | MES | 260326 | `genesis` | CarPlay audio, CarPlay core, audio converter, identification | - |
| G70 (1 product) | USA | 260507 | `genesis` | CarPlay audio, CarPlay core, audio converter, identification | - |
| Creta, Kona Electric, Palisade (5 products) | BRA | 260415 | `hmc_br` | CarPlay audio, CarPlay core, identification | - |
| Hyundai Palisade (1 product) | USA | 260507 | `lx2pe` | CarPlay audio, CarPlay core, audio converter, identification | - |
| Creta Electric, Alcazar, Tucson, Verna, Exter, i20 (V102) (6 products) | IND | 260430 | `hmc_in` | CarPlay audio, CarPlay core, audio converter, identification | - |
| Creta, Tucson, Venue, Verna, Exter, i20 (V010) (7 products) | IND | 260430 | `hmc_in` | CarPlay audio, CarPlay core, audio converter, identification | - |
| Sportage (and Hybrid, Plug-in Hybrid), Forte, Carnival 2022, Niro Hybrid and Plug-in Hybrid, Soul, Seltos 2024 (9 products) | USA | 260507 | `nq5` | CarPlay audio, CarPlay core, audio converter, identification | - |
| Carnival (1 product) | USA | 260507 | `nq5` | CarPlay audio, CarPlay core, audio converter, identification | - |
| Telluride (1 product) | USA | 260507 | `nq5` | CarPlay audio, CarPlay core, audio converter, identification | - |
| Niro EV (1 product) | USA | 260507 | `nq5` | CarPlay audio, CarPlay core, audio converter, identification | - |
| G70 2023 (1 product) | KOR | 260902 | `genesis_se` | CarPlay audio, CarPlay core, identification | - |
| G70 2024 (1 product) | MES | 260326 | `genesis_se` | CarPlay audio, CarPlay core, audio converter, identification | - |
| Inster (1 product) | JPN | 260729 | `ax1ev_jp` | CarPlay audio, CarPlay core, identification | - |
| Ioniq 6 (1 product) | KOR | 260902 | `ceev_kr` | CarPlay audio, CarPlay core, identification | - |
| Ioniq 6 (1 product) | SGP | 260907 | `ceev_sg` | CarPlay audio, CarPlay core, identification | - |
| Avante 2023+, Casper Electric, Porter II (8 products) | KOR | 260902 | `hmcse_kr` | CarPlay audio, CarPlay core, identification | - |
| Stargazer Cartenz X (1 product) | IDN | 260907 | `ks_id` | CarPlay audio, CarPlay core, identification | - |
| Creta 2025, Exter, Verna (4 products) | IND | 260430 | `hmcse_in` | CarPlay audio, CarPlay core, audio converter, identification | - |
| Niro 2025, Bongo III (6 products) | KOR | 260902 | `kiase_kr` | CarPlay audio, CarPlay core, identification | - |
| Niro EV (1 product) | CAN | 260206 | `sg225` | CarPlay audio, CarPlay core, audio converter, identification | - |
| Creta Electric (1 product) | IND | 260902 | `hmc_in` | CarPlay audio, CarPlay core, identification | - |

Where a build has no stock hotspot feature file (the Korean builds among them), HMG-API adds its
own for this mod, as on the Korean Kia build; `test.sh` checks it on every build above.
On the US Kia 260903 builds, the first US setups are in [kia-260903.md](kia-260903.md); the rest
of their products and the Canadian ones are in the table above.
Android Auto turn-by-turn on these builds is in
[Phone Turn-by-Turn](https://github.com/Open-HMG/projection-tbt), its own mod from 3.0.
