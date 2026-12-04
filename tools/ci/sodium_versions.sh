#!/usr/bin/env bash
# Newest Fabric *release* builds (betas are built with a newer Loom than this project uses) of Sodium and Sodium Extra for 1.21.11, handed to Gradle as properties.
set -euo pipefail
args=""
for pair in sodium:sodiumVersion sodium-extra:sodiumExtraVersion; do
  slug=${pair%%:*}; prop=${pair##*:}
  json=$(curl -sS --fail -A "tempest-ci" "https://api.modrinth.com/v2/project/$slug/version?game_versions=%5B%221.21.11%22%5D&loaders=%5B%22fabric%22%5D")
  echo "$json" | python3 -c 'import json,sys; [print("AVAILABLE", v["version_number"], v["version_type"], v["date_published"][:10]) for v in json.load(sys.stdin)[:8]]'
  read -r id num < <(echo "$json" | python3 -c 'import json,sys; v=json.load(sys.stdin); r=[x for x in v if x["version_type"]=="release"] or v; print(r[0]["id"], r[0]["version_number"])')
  echo "USING $slug $num ($id)"
  args="$args -P$prop=$id"
done
echo "TEST_ARGS=$args" >> "$GITHUB_ENV"
