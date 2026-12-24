#!/bin/sh
# Host-only compatibility and apply/restore regression (no NEMESIS packages from 3.0: HMG-API 2.0).
set -e
exec python3 "$(dirname "$0")/test.py"
