#!/usr/bin/env bash
# Temporary: shows how Sodium Extra gates particles and what its options look like.
d=$(mktemp -d)
url=$(curl -sS --fail -A tempest-ci "https://api.modrinth.com/v2/project/sodium-extra/version?game_versions=%5B%221.21.11%22%5D&loaders=%5B%22fabric%22%5D" \
  | python3 -c 'import json,sys; v=json.load(sys.stdin); r=[x for x in v if x["version_type"]=="release"] or v; print(r[0]["files"][0]["url"])')
curl -sS --fail -A tempest-ci -o "$d/se.jar" "$url"
echo "@@LIST"; unzip -l "$d/se.jar" | awk '{print $4}' | grep -Ei 'particle|options|\.json$|\.jar$'
echo "@@MIXINS"; for f in $(unzip -l "$d/se.jar" | awk '{print $4}' | grep -E 'mixins.*\.json$'); do echo "--- $f"; unzip -p "$d/se.jar" "$f"; echo; done
for c in $(unzip -l "$d/se.jar" | awk '{print $4}' | grep -E 'mixin/particle/.*\.class$|SodiumExtraClientMod\.class$'); do
  n=${c%.class}
  echo "@@CLASS $n"
  javap -p -v -cp "$d/se.jar" "${n//\//.}" | grep -E '^(public|final|abstract|class)|^  [a-zA-Z].*[;)]$|invoke|getfield|value=|method=|target=' | grep -vE '^\s*#[0-9]' | head -60
done
true
