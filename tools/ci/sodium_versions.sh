#!/usr/bin/env bash
# Newest Fabric builds of Sodium and Sodium Extra for 1.21.11, handed to Gradle as properties.
set -euo pipefail
args=""
for pair in sodium:sodiumVersion sodium-extra:sodiumExtraVersion; do
  slug=${pair%%:*}; prop=${pair##*:}
  json=$(curl -sS --fail -A "tempest-ci" "https://api.modrinth.com/v2/project/$slug/version?game_versions=%5B%221.21.11%22%5D&loaders=%5B%22fabric%22%5D")
  id=$(echo "$json" | python3 -c 'import json,sys; print(json.load(sys.stdin)[0]["id"])')
  num=$(echo "$json" | python3 -c 'import json,sys; print(json.load(sys.stdin)[0]["version_number"])')
  echo "USING $slug $num ($id)"
  args="$args -P$prop=$id"
done
echo "TEST_ARGS=$args" >> "$GITHUB_ENV"
