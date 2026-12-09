#!/bin/sh
# What the Kotlin port has of each Swift source and test of the Apple app, at the commit in PORTED_FROM:
# scripts/port_census.py says how it counts. With names as arguments it exits 1 while one of them is red.
set -eu
exec python3 "$(dirname "$0")/port_census.py" "$@"
