#!/bin/sh
set -eu
cd "$(dirname "$0")"
if [ "$#" -gt 0 ]; then export MMM_SERVER_URL="$1"; fi
exec ./run.command --connect
