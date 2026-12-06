"""Erzeugt die Telekinesis-Texturen (selbst gezeichnet, keine externen Quellen):
  textures/gui/power/telekinesis.png   32x32 Symbol fuer Power Wheel und HUD
  textures/entity/telekinesis_energy.png  64x64 Energie-Huelle fuer die schwebenden Bloecke (eine Wuerfelseite)
Aufruf: python3 gen_telekinesis_textures.py <icon_out.png> <energy_out.png>
"""
import sys, math
import numpy as np
from PIL import Image, ImageDraw


def icon(path):
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = im.load()
    # weiche violette Aura
    for y in range(32):
        for x in range(32):
            d = math.hypot(x - 15.5, y - 15.5)
            a = max(0.0, 1.0 - d / 15.5) ** 1.8
            if a > 0.04:
                px[x, y] = (150, 70, 255, int(150 * a))
    d = ImageDraw.Draw(im)
    OUT = (40, 10, 80, 255)

    def cube(cx, cy, s, top, left, right, outline=OUT):
        h = s // 2
        t = (cx, cy - s)
        rt = (cx + s, cy - h)
        rb = (cx + s, cy + h)
        b = (cx, cy + s)
        lb = (cx - s, cy + h)
        lt = (cx - s, cy - h)
        c = (cx, cy)
        d.polygon([t, rt, c, lt], fill=top)
        d.polygon([lt, c, b, lb], fill=left)
        d.polygon([c, rt, rb, b], fill=right)
        for a, bb in [(t, rt), (rt, rb), (rb, b), (b, lb), (lb, lt), (lt, t), (lt, c), (c, rt), (c, b)]:
            d.line([a, bb], fill=outline)

    # grosser zentraler Block
    cube(16, 17, 8, (225, 190, 255, 255), (120, 60, 200, 255), (160, 90, 235, 255))
    # kleine schwebende Bloecke
    cube(5, 8, 3, (210, 170, 255, 255), (110, 50, 190, 255), (150, 80, 225, 255))
    cube(27, 6, 2, (210, 170, 255, 255), (110, 50, 190, 255), (150, 80, 225, 255))
    cube(26, 26, 3, (210, 170, 255, 255), (110, 50, 190, 255), (150, 80, 225, 255))
    cube(6, 26, 2, (210, 170, 255, 255), (110, 50, 190, 255), (150, 80, 225, 255))
    # Funken
    for (x, y, col) in [(15, 3, (255, 255, 255, 255)), (2, 17, (230, 200, 255, 255)), (29, 16, (255, 255, 255, 255)),
                        (16, 30, (230, 200, 255, 255)), (10, 3, (200, 150, 255, 255)), (22, 29, (200, 150, 255, 255))]:
        px[x, y] = col
    # Glanzpunkt auf dem Hauptblock
    px[14, 11] = (255, 255, 255, 255)
    px[15, 11] = (255, 240, 255, 255)
    im.save(path)


def energy(path):
    S = 64
    u = (np.arange(S)[None, :] + 0.5) / S
    v = (np.arange(S)[:, None] + 0.5) / S
    # Abstand zum Rand: leuchtender Rahmen
    edge = np.minimum(np.minimum(u, 1 - u), np.minimum(v, 1 - v))
    frame = np.clip(1.0 - edge / 0.09, 0.0, 1.0) ** 1.5
    # diagonale Energielinien (nahtlos genug, da nur Beiwerk)
    def line(ph, sig):
        dd = ph - np.round(ph)
        return np.exp(-(dd / sig) ** 2)
    lines = np.maximum(line(4 * (u + v), 0.06), 0.7 * line(3 * (u - v) + 0.3, 0.07))
    glow = 0.5 + 0.5 * np.sin(2 * np.pi * (2 * u + 3 * v))
    inten = np.clip(frame + 0.55 * lines, 0.0, 1.0)
    base_a = 70 + 40 * glow
    a = base_a * (1 - inten) + 255 * inten
    c0 = np.array([140, 60, 235], dtype=float)
    c1 = np.array([235, 200, 255], dtype=float)
    rgb = c0[None, None, :] * (1 - inten[..., None]) + c1[None, None, :] * inten[..., None]
    Image.fromarray(np.dstack([rgb, a]).clip(0, 255).astype(np.uint8), "RGBA").save(path)


if __name__ == "__main__":
    icon(sys.argv[1])
    energy(sys.argv[2])
