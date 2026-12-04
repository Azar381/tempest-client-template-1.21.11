"""Checks the built JAR: metadata, every entrypoint and mixin class, and the bundled resource packs."""
import json
from pathlib import Path, PurePosixPath
from zipfile import ZipFile

jars = [j for j in Path("build/libs").glob("tempest-client-*.jar") if not j.name.endswith(("-sources.jar", "-dev.jar"))]
assert len(jars) == 1, f"expected one JAR, found {jars}"
with ZipFile(jars[0]) as z:
    names = set(z.namelist())
    meta = json.loads(z.read("fabric.mod.json"))
    assert meta["id"] == "tempestwings", meta["id"]
    classes = [e for v in meta["entrypoints"].values() for e in v]
    mixins = json.loads(z.read("tempestwings.mixins.json"))
    classes += [f"{mixins['package']}.{m}" for m in mixins.get("client", []) + mixins.get("mixins", [])]
    missing = [c for c in classes if c.replace(".", "/") + ".class" not in names]
    assert not missing, f"missing classes: {missing}"
    for n in names:
        if n.endswith((".json", ".mcmeta")) and n.startswith(("assets/", "resourcepacks/")):
            json.loads(z.read(n))
    packs = {PurePosixPath(n).parts[1] for n in names if n.startswith("resourcepacks/") and len(PurePosixPath(n).parts) > 2}
    assert len(packs) == 27, f"expected 27 resource packs, found {len(packs)}"
    assert not any("gametest" in n for n in names), "test code leaked into the JAR"
print(f"BUILD VERIFIED: {jars[0].name} ({jars[0].stat().st_size:,} bytes), {len(classes)} entrypoint/mixin classes, {len(packs)} packs")
