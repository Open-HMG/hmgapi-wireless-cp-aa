#!/bin/sh
# Host test of the Wireless mod's Reconnect: dipo/Reconnect on a fake clock with a fake hotspot,
# home Wi-Fi and phone (when it tries by itself, what a press does, an iPhone's way back, every
# sentence of the popup); the CarPlay bridge's half of it, the real dipo/Bridge.again with
# Android stand-ins and a fake Bluetooth manager; all of DiPO's part together (ReconnectHost,
# PhoneProjection, Reconnect and Bridge) on a made-up car; then the popup's part,
# popup/ReconnectPopup; and HotspotAddress, the address the Android Auto app gives the phone. No
# manufacturer files.
set -e
cd "$(dirname "$0")"
CP=$(mktemp -d); trap 'rm -rf "$CP"' EXIT
JAVA=../../src/hmgapi/mods/wireless/dipo
javac --release 8 -Xlint:-options -nowarn -d "$CP/logic" $(find test -name '*.java') "$JAVA/Reconnect.java"
java -cp "$CP/logic" hmgapi.mods.wireless.dipo.ReconnectTest
# the bridge without Reconnect's classes: it mustn't need them
javac --release 8 -Xlint:-options -nowarn -d "$CP/bridge" $(find stubs bridge ../../stubs -name '*.java') \
    "$JAVA/Bridge.java" "$JAVA/CpTx.java" "$JAVA/Reattach.java" "$JAVA/RgWatch.java"
java -cp "$CP/bridge" hmgapi.mods.wireless.dipo.BridgeAgainTest
# DiPO's part as a whole; "old": on an HMG-API without Wifi.takeForProjection
javac --release 8 -Xlint:-options -nowarn -d "$CP/host" $(find stubs bridge host ../../stubs -name '*.java') \
    "$JAVA/Bridge.java" "$JAVA/CpTx.java" "$JAVA/Reattach.java" "$JAVA/RgWatch.java" \
    "$JAVA/Reconnect.java" "$JAVA/ReconnectHost.java" "$JAVA/PhoneProjection.java"
java -cp "$CP/host" hmgapi.mods.wireless.dipo.ReconnectHostTest
javac --release 8 -Xlint:-options -nowarn -cp "$CP/host" -d "$CP/old" old/hmgapi/hook/Wifi.java
java -cp "$CP/old:$CP/host" hmgapi.mods.wireless.dipo.ReconnectHostTest old
# on a build whose Phone Projection manager lacks a call
for call in requestWLDeviceConnectStatusUpdate requestWLDeviceReadyStatusUpdate sendConnectPPFromBT; do
    mkdir -p "$CP/lacks/src"
    sed "s/ $call(/ lacking(/" host/android/phoneprojection/PPManager.java > "$CP/lacks/src/PPManager.java"
    javac --release 8 -Xlint:-options -nowarn -cp "$CP/host" -d "$CP/lacks" "$CP/lacks/src/PPManager.java"
    java -cp "$CP/lacks:$CP/host" hmgapi.mods.wireless.dipo.ReconnectHostTest lacks "$call"
done
# the popup's part, with a stand-in for the car's dialog
javac --release 8 -Xlint:-options -nowarn -d "$CP/popup" $(find popup -name '*.java') ../../src/hmgapi/mods/wireless/popup/ReconnectPopup.java
java -cp "$CP/popup" hmgapi.mods.wireless.popup.PopupTest
# the hotspot's address in the Android Auto app
javac --release 8 -Xlint:-options -nowarn -d "$CP/address" $(find address -name '*.java') $(find stubs -name '*.java' ! -path '*/hmgapi/*') \
    host/hmgapi/hook/LoadedApp.java host/android/net/wifi/WifiManager.java ../../src/hmgapi/mods/wireless/HotspotAddress.java
java -cp "$CP/address" hmgapi.mods.wireless.HotspotAddressTest
