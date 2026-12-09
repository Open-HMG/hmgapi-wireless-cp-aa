#!/bin/sh
# Host test of the Wireless mod's queue for GPM's Bluetooth manager calls (BtcmQueue: real
# threads, a fake Bluetooth manager that takes 1.2 s, the hooked method re-entered by the
# worker's own call), with a control that stock (synchronous) GPM fails.
set -e
cd "$(dirname "$0")"
CP=$(mktemp -d); trap 'rm -rf "$CP"' EXIT
javac --release 8 -Xlint:-options -nowarn -d "$CP" $(find test -name '*.java') ../../src/hmgapi/mods/wireless/BtcmQueue.java
java -cp "$CP" hmgapi.mods.wireless.BtcmQueueTest
