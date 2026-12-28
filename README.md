# Wireless CarPlay + Android Auto for HMG-API

Use wireless CarPlay and Android Auto on a compatible Gen5W head unit through the
car's own Wi-Fi hotspot.

> **Turn-by-turn moved (from 3.0).** Your phone's directions on the instrument cluster
> and HUD are now their own mod,
> [Phone Turn-by-Turn](https://github.com/Open-HMG/projection-tbt), which works
> for wired phones too. Install it next to this one to keep them, after updating this mod
> to 3.0 (next to 2.x, which still has the same hooks, it would turn this mod off). It takes
> over the turn-by-turn settings you had here. Versions 2.x of this mod still include
> turn-by-turn. **3.0 is set up but not released**, and hasn't been on
> a car yet. More in [Updating from 2.x](#updating-from-2x-turn-by-turn-is-its-own-mod).

[Download the mod](https://github.com/Open-HMG/hmgapi-wireless-cp-aa/releases) ·
[Confirmed cars](#confirmed-cars) ·
[Install and connect](#install-and-connect) ·
[Get help](#troubleshooting)

## Confirmed cars

These are the model, region and firmware combinations with documented on-car
results. Check the six-digit firmware suffix under **Settings → General →
Software info**. The mod requires a Gen5W head unit with Wi-Fi hardware and an
enabled HMG-API hook map. [HMG-API supported cars and hook maps](https://github.com/Open-HMG/HMG-API/wiki/Supported-cars)

| Car | Region | Firmware |
| --- | --- | --- |
| Kia EV6 (`CVEV`) | USA | `260507` |
| Hyundai Ioniq 5 (`NEEV`, `NEEV23`) | USA | `260507` |
| Hyundai Ioniq 6 (`CEEV`) | USA | `260507`, `260903` |
| Hyundai Ioniq 6 (`CEEV`) | Canada | `260206`, `260903` |
| Hyundai Elantra N (`CN7NPE`) | USA | `260903` |
| Kia K5 | USA | `260507` |

For the full list of model codes and firmware the installer accepts, see
[`system` in the mod manifest](wireless-carplay-aa/mod.json#L21).

## Install and connect

1. Install or update HMG-API. Mod version **3.0** requires **HMG-API
   2.0.0 or newer** (on HMG-API 1.1, stay on 2.2). [HMG-API installation guide](https://github.com/Open-HMG/HMG-API/wiki/Installing-HMG-API)
2. Download `wireless-carplay-aa-<version>.zip` and copy it, still zipped, into
   `HMGAPI/updates/` on a USB stick. [Mod releases](https://github.com/Open-HMG/hmgapi-wireless-cp-aa/releases)
3. Plug in the stick. In HMG-API's **Updates**, select **Check the USB stick**,
   then **Wireless CarPlay + Android Auto**. On the main screen, tap **Apply changes**. Restart the
   head unit if prompted.
4. Remove the installation stick. If the phone was already paired, delete it
   from **Device Connections** on the head unit. On the phone, forget the car in
   Bluetooth and remove it from CarPlay or Android Auto settings.
5. With Bluetooth and Wi-Fi on, open **Phone Projection → Device Connections**
   on the head unit and pair the phone.

The guide also covers adb, updates and removal:
[Installing and removing mods](https://github.com/Open-HMG/HMG-API/wiki/Installing-and-removing-mods)

Updates require the same author key as the installed copy. If you installed a
test build signed with a different key, remove it and apply the removal before
installing the release. To uninstall an app-installed copy, choose **Remove**
in HMG-API and tap **Apply changes** to restore the files the mod changed.

## Updating from 2.x: turn-by-turn is its own mod

From 3.0, this mod only does the wireless connection. Directions on the cluster and HUD
are [Phone Turn-by-Turn](https://github.com/Open-HMG/projection-tbt)
(`projection-tbt`). To keep them:

1. **Update this mod to 3.0 first.**
2. **Then install Phone Turn-by-Turn** (its first release, 1.0.0-beta.1, comes out with
   3.0.0-beta.1). Installed next to 2.x, it turns this mod's hooks off (2.x has the same
   turn-by-turn hooks, and HMG-API loads only one), so wireless stops until this mod is 3.0.
3. Your turn-by-turn settings come with you: Phone Turn-by-Turn takes over the ones you
   had in this mod the first time it starts (they're under **Phone Turn-by-Turn** in the
   HMG-API app from then on).

Don't want turn-by-turn? Update to 3.0 and stop there. Going back: remove Phone
Turn-by-Turn first, then install 2.2, which has turn-by-turn built in.

Using the EV models mod (`egmp-aa-ev`)? It isn't ready for 3.0 yet: stay on 2.x until an
`egmp-aa-ev` release says it works with Wireless 3.0.

## Features and settings

Open the mod in HMG-API to change its settings. Tap **Save settings** before
**Apply changes**, then restart the head unit if prompted.

- **CarPlay audio and Now Playing** add music and Siri over Wi-Fi, let wired
  CarPlay music play at 48 kHz too, and refresh song, artist and album art after
  connection.
- **Phone Projection** opens **Device Connections** from the settings menu on US
  and Canadian builds. USB drives and hubs can stay plugged in without
  triggering wired Android Auto.
- **Turn-by-turn directions** on the cluster and HUD come from the
  [Phone Turn-by-Turn](https://github.com/Open-HMG/projection-tbt) mod. With both
  installed, this mod keeps the iPhone's route guidance flowing after wireless CarPlay's
  Bluetooth-to-Wi-Fi handover. [How the two mods work together](docs/tbt-contract.md)
- **Reconnect** helps when wireless Android Auto or CarPlay didn't come up, or stopped
  because the car went over to your home Wi-Fi. Tap **Phone Projection** on the home screen:
  the car's popup says what is wrong and has a **Reconnect** button. Switching back from home
  Wi-Fi needs an HMG-API version that can do it; without it the popup says to wait until the
  car leaves home Wi-Fi. If the car lost its link to an Android phone, the button disconnects
  and connects Bluetooth again; it isn't offered during a call. The mod also tries once by
  itself each time the car's hotspot starts late, or goes off and on while your phone is
  projecting; after three such tries in an hour that bring nothing, it leaves it to the button.
  If the hotspot's restart cut Android Auto off and the phone's link doesn't come back, it
  connects Bluetooth again by itself, about a minute later and once: a notice says so, and
  music and spoken directions stop for a moment. It waits for a call to end first, does this
  three times an hour at most, and never for a phone you disconnected or that left.
  When the hotspot comes back with another address, as with HMG-API's second hotspot, Android
  Auto uses the new one: you don't have to remove and add your phone again.

## Troubleshooting

- **Your phone finds the car but won't connect.** Try the hotspot firewall
  option for CarPlay or Android Auto in the mod's settings. Both options are off
  by default. Tap **Save settings**, then **Apply changes**, and retry.
  [CarPlay setup notes](docs/cn7npe-usa-260903.md) ·
  [Android Auto setup notes](docs/ioniq6-can-260206.md)
- **It connected before, but not now.** Tap **Phone Projection** on the home screen, then
  **Reconnect**. If that doesn't help, turn Bluetooth off and on again on the phone.
- **The popup says to enable an option, with Settings and Close.** After a reset or an update
  the car shows this until Phone Projection's settings were set once, even though it's on. If
  your phone is connected by Bluetooth, **Reconnect** is there too. If you turned projection
  off yourself, the popup stays as the car made it.
- **HMG-API says the hook map is missing.** Send a Car Report to
  [HMG-API](https://github.com/Open-HMG/HMG-API/issues/new/choose).
- **Need more help?** Use **Add my car** if the car or firmware is missing from
  the mod manifest. For a bug, include your car, firmware, phone and installed
  versions. Attach a Car Report if you can.
  [Open a mod issue](https://github.com/Open-HMG/hmgapi-wireless-cp-aa/issues/new/choose) ·
  [Export a Car Report](https://github.com/Open-HMG/HMG-API/wiki/Car-Report)

## Hook points this mod is waiting for

| For | Point | Where it stands |
|---|---|---|
| The USB port's power cycle a few seconds into a wireless CarPlay session (issue #372 in HMG-API) | `dipo.service.reset_usb` | [HMG-API #392](https://github.com/Open-HMG/HMG-API/pull/392), open |

## Contributing

Build and test the mod, add hook points, or integrate another mod with the
CarPlay identification API. [Contributor guide](CONTRIBUTING.md)

## Credits

- **[VysseCodes](https://github.com/VysseCodes)**: this mod,
  [HMG-API](https://github.com/Open-HMG/HMG-API) and, before them,
  [HMG Leafia Plus](https://github.com/VysseCodes/HMG-Leafia-Plus): the CarPlay Bluetooth
  bridge, the Wi-Fi session and audio patches, and the audio converter.
- **[xwtk](https://github.com/xwtk)**: [NEMESIS](https://github.com/xwtk/hmg_nemesis) and
  its package *Enable Wireless Features* (`wireless.projection`), which the hotspot and
  feature changes build on.
- **[Isaac Wisdom](https://github.com/isaacwisdom)**: the shared CarPlay identity API,
  CarPlay fixes and reviews.
- **Bryan Lieberman, AwsomeFox, SafariForest, lemoyneiv, mantene, hwjang1, Weab-chan,
  Narayan, Joshua Auger, Ian Fisher, DrTaru, Conor McBride** and everyone else in this
  repository's history (`git shortlog -sn`), and the owners who tested builds and sent
  Car Reports.
- **[zpoon](https://github.com/zpoon)** ([Evergreen](https://github.com/zpoon/gen5w-Evergreen))
  for reviews and fixes across Open-HMG.

## License

[AGPL-3.0](LICENSE)
