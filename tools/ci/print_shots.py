"""Writes every game-test screenshot into the job log as small base64 JPEGs, so they can be reviewed from the log."""
import base64, io
from pathlib import Path
from PIL import Image

for png in sorted(Path("build/run/productionClientGameTest/screenshots").glob("*.png")):
    buf = io.BytesIO()
    Image.open(png).convert("RGB").save(buf, "JPEG", quality=72)
    data = base64.b64encode(buf.getvalue()).decode()
    print(f"@@SHOT {png.stem}")
    for i in range(0, len(data), 4000):
        print("@@B " + data[i:i + 4000])
    print("@@END")
