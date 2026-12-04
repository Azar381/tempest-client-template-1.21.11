"""Draws the particle atlas: white shapes with soft alpha, tinted in game. 4 x 3 cells of 64 px.

Cell order must match TempestParticles.Sprite.
"""
from pathlib import Path
import numpy as np
from PIL import Image

N = 64
SS = 4  # supersample
OUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/tempestwings/textures/particle"

c = (np.arange(N * SS) + 0.5) / (N * SS) * 2 - 1
X, Y = np.meshgrid(c, c)  # -1..1, y down
R = np.hypot(X, Y)
A = np.arctan2(Y, X)


def soft(d, edge):
    return np.clip((edge - d) / edge, 0, 1)


def noise(seed, cells):
    rng = np.random.default_rng(seed)
    g = Image.fromarray((rng.random((cells, cells)) * 255).astype(np.uint8)).resize((N * SS, N * SS), Image.BICUBIC)
    return np.asarray(g, dtype=float) / 255


def glow():
    return np.clip(np.exp(-(R / 0.34) ** 2) * 0.9 + soft(R, 0.88) ** 3 * 0.35, 0, 1)


def spark():
    arms = np.exp(-np.abs(X) / 0.035) * soft(np.abs(Y), 0.88) ** 2 + np.exp(-np.abs(Y) / 0.035) * soft(np.abs(X), 0.88) ** 2
    return np.clip(arms + np.exp(-(R / 0.16) ** 2), 0, 1)


def streak():
    return np.clip(np.exp(-(X / 0.075) ** 2) * soft(np.abs(Y), 0.86) ** 0.8 + np.exp(-((X / 0.2) ** 2 + (Y / 0.4) ** 2)) * 0.35, 0, 1)


def ring():
    return np.clip(np.exp(-((R - 0.66) / 0.055) ** 2) + np.exp(-((R - 0.66) / 0.17) ** 2) * 0.25, 0, 1)


def flame():
    yy = (Y - 0.2) / np.where(Y < 0.2, 1.45, 0.75)
    xx = X / (0.55 * np.clip(0.55 + (Y + 0.85) * 0.45, 0.1, 1))
    d = np.hypot(xx, yy) + (noise(3, 9) - 0.5) * 0.28
    return np.clip(soft(d, 0.72) * 1.7, 0, 1) * soft(R, 0.95).clip(0, 1) ** 0.15


def smoke():
    d = R + (noise(11, 7) - 0.5) * 0.45
    return np.clip(soft(d, 0.8) * 1.35, 0, 1) * (0.55 + 0.45 * noise(29, 12))


def snow():
    a = np.zeros_like(R)
    for k in range(3):
        t = k * np.pi / 3
        u = X * np.cos(t) + Y * np.sin(t)
        v = -X * np.sin(t) + Y * np.cos(t)
        a = np.maximum(a, np.exp(-(v / 0.045) ** 2) * (np.abs(u) < 0.8))
        for s in (-1, 1):  # side branches
            du = u * s - 0.45
            branch = np.exp(-((np.abs(v) - du * 0.9) / 0.04) ** 2) * ((du > 0) & (du < 0.22))
            a = np.maximum(a, branch)
    return np.clip(a + np.exp(-(R / 0.13) ** 2), 0, 1)


def feather():
    u, v = (X + Y) / np.sqrt(2), (-X + Y) / np.sqrt(2)  # tilted 45 degrees
    half = 0.27 * np.sqrt(np.clip(1 - (u / 0.9) ** 2, 0, 1))
    body = np.clip((half - np.abs(v)) / 0.05, 0, 1) * (0.55 + 0.25 * (np.sin((u + np.abs(v) * 1.4) * 38) > -0.4))
    shaft = np.exp(-(v / 0.022) ** 2) * (np.abs(u) < 0.92)
    return np.clip(body + shaft, 0, 1)


def rune():
    d = np.abs(X) + np.abs(Y)
    return np.clip(np.exp(-((d - 0.62) / 0.045) ** 2) + np.exp(-((d - 0.24) / 0.07) ** 2) + np.exp(-((d - 0.62) / 0.2) ** 2) * 0.2, 0, 1)


def petal():
    yy = Y / 0.78
    half = 0.46 * np.sqrt(np.clip(1 - yy ** 2, 0, 1)) * (1 - 0.35 * np.clip(yy, 0, 1))
    notch = np.clip((np.hypot(X, Y + 0.82) - 0.2) / 0.05, 0, 1)
    return np.clip((half - np.abs(X)) / 0.05, 0, 1) * notch * (0.75 + 0.25 * soft(R, 1.0))


def mote():
    return np.clip(np.clip((0.3 - R) / 0.06, 0, 1) + np.exp(-(R / 0.45) ** 2) * 0.45 * soft(R, 0.9) ** 0.5, 0, 1)


def solid():
    return np.ones_like(R)


SHAPES = [glow, spark, streak, ring, flame, smoke, snow, feather, rune, petal, mote, solid]

atlas = Image.new("RGBA", (N * 4, N * 3), (255, 255, 255, 0))
for i, f in enumerate(SHAPES):
    a = f()
    if f is not solid:
        a = a * np.clip((0.96 - np.maximum(np.abs(X), np.abs(Y))) / 0.06, 0, 1)  # keep a clear border
    alpha = Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8)).resize((N, N), Image.LANCZOS)
    cell = Image.new("RGBA", (N, N), (255, 255, 255, 0))
    cell.putalpha(alpha)
    atlas.paste(cell, ((i % 4) * N, (i // 4) * N))

OUT.mkdir(parents=True, exist_ok=True)
atlas.save(OUT / "atlas.png")
(OUT / "atlas.png.mcmeta").write_text('{"texture": {"blur": true, "clamp": true}}\n')
bg = Image.new("RGBA", atlas.size, (11, 11, 15, 255))
bg.alpha_composite(atlas)
bg.resize((atlas.width * 2, atlas.height * 2)).save("/tmp/atlas_preview.png")
print("atlas written")
