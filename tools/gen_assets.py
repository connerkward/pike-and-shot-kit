#!/usr/bin/env python3
"""Generate every pikeshot_kit asset and data file: 16x16 item icons, on-body model textures (UVs match
client/KitModels.java), item models, en_us lang, recipes, recipe-book unlock advancements, item tags, Curios slot data.

All art is drawn here from primitives (no assets copied from any mod). Deterministic (seeded noise), so a re-run is a
no-op unless this file changed. Usage: python3 tools/gen_assets.py [--sheet out.png]   (needs Pillow)
"""
import json, math, random, sys
from pathlib import Path
from PIL import Image

MOD = 'tradewind_pike_and_shot'
ROOT = Path(__file__).resolve().parent.parent / 'src/main/resources'
A = ROOT / 'assets' / MOD
D = ROOT / 'data'

COLORS = ['white', 'orange', 'magenta', 'light_blue', 'yellow', 'lime', 'pink', 'gray', 'light_gray', 'cyan', 'purple',
          'blue', 'brown', 'green', 'red', 'black']
# Vanilla DyeColor texture diffuse colours (used only to tint the sash ICONS; the worn sash is tinted in code).
DYE = {'white': 0xF9FFFE, 'orange': 0xF9801D, 'magenta': 0xC74EBD, 'light_blue': 0x3AB3DA, 'yellow': 0xFED83D,
       'lime': 0x80C71F, 'pink': 0xF38BAA, 'gray': 0x474F52, 'light_gray': 0x9D9D97, 'cyan': 0x169C9C,
       'purple': 0x8932B8, 'blue': 0x3C44AA, 'brown': 0x835432, 'green': 0x5E7C16, 'red': 0xB02E26, 'black': 0x1D1D21}

def hx(c):
    return ((c >> 16) & 255, (c >> 8) & 255, c & 255, 255)

# Palette: period leather, horn, turned wood, brass, blackened steel. Each ramp is light -> dark.
LEATHER = [hx(0xB07A48), hx(0x8F5C33), hx(0x6E4325), hx(0x4E2E19), hx(0x33200F)]
TAN = [hx(0xC9A271), hx(0xAA8253), hx(0x88643C), hx(0x664A2B), hx(0x45311C)]
BLACKL = [hx(0x5A4A40), hx(0x40342D), hx(0x2C2420), hx(0x1E1916), hx(0x120F0D)]
BRASS = [hx(0xF6E08A), hx(0xDDB64A), hx(0xB48A2C), hx(0x80601C), hx(0x52400F)]
IRON = [hx(0xEDEEF2), hx(0xC4C7CF), hx(0x9497A2), hx(0x666A75), hx(0x3E414A)]
HORN = [hx(0xF2E6C4), hx(0xE0C890), hx(0xC4A268), hx(0x947244), hx(0x5E462A)]
WOOD = [hx(0xC08A50), hx(0x9E6C38), hx(0x7C5228), hx(0x5A3A1C), hx(0x3A2410)]
CORD = [hx(0xE2D2A8), hx(0xC8B482), hx(0xA48E5E), hx(0x7A6842)]
CLOTH = [hx(0xFFFFFF), hx(0xE4E4E4), hx(0xC4C4C4), hx(0xA0A0A0), hx(0x787878)]  # greyscale, tinted later
CLEAR = (0, 0, 0, 0)

def mul(c, k):
    return (min(255, int(c[0] * k)), min(255, int(c[1] * k)), min(255, int(c[2] * k)), c[3])

def tint(c, rgb):
    r, g, b = (max(40, (rgb >> 16) & 255), max(40, (rgb >> 8) & 255), max(44, rgb & 255))
    return (c[0] * r // 255, c[1] * g // 255, c[2] * b // 255, c[3])

class Canvas:
    def __init__(self, w=16, h=16):
        self.w, self.h = w, h
        self.px = [[CLEAR] * w for _ in range(h)]

    def set(self, x, y, c):
        x, y = int(x), int(y)
        if 0 <= x < self.w and 0 <= y < self.h and c is not None: self.px[y][x] = c

    def get(self, x, y):
        return self.px[y][x] if 0 <= x < self.w and 0 <= y < self.h else CLEAR

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1): self.set(x, y, c)

    def outline(self, k=0.5):
        """Darken opaque pixels that touch transparency (vanilla-style self-coloured outline)."""
        edge = [(x, y) for y in range(self.h) for x in range(self.w) if self.px[y][x][3]
                and any(self.get(x + dx, y + dy)[3] == 0 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
        for x, y in edge: self.px[y][x] = mul(self.px[y][x], k)

    def img(self):
        im = Image.new('RGBA', (self.w, self.h))
        im.putdata([p for row in self.px for p in row])
        return im

def thick_curve(cv, pts, widths, ramp, steps=60):
    """A tube along a polyline (Catmull-like via linear segments), lit from the top-left."""
    for i in range(steps + 1):
        t = i / steps
        seg = t * (len(pts) - 1); j = min(int(seg), len(pts) - 2); f = seg - j
        x = pts[j][0] + (pts[j + 1][0] - pts[j][0]) * f
        y = pts[j][1] + (pts[j + 1][1] - pts[j][1]) * f
        r = widths[0] + (widths[1] - widths[0]) * t
        for yy in range(int(y - r - 1), int(y + r + 2)):
            for xx in range(int(x - r - 1), int(x + r + 2)):
                d = math.hypot(xx + .5 - x, yy + .5 - y)
                if d <= r:
                    lit = ((x - (xx + .5)) + (y - (yy + .5))) / (2 * max(r, .5))  # >0 = toward top-left
                    k = 0 if lit > .45 else 1 if lit > 0 else 2 if lit > -.45 else 3
                    cv.set(xx, yy, ramp[k])

# ---------------------------------------------------------------- item icons
def icon_belt(sword=False):
    cv = Canvas()
    cx, cy, rx, ry = 8.5, 8.0, 6.6, 5.4
    for y in range(16):
        for x in range(16):
            e = ((x + .5 - cx) / rx) ** 2 + ((y + .5 - cy) / ry) ** 2
            ei = ((x + .5 - cx) / (rx - 2.6)) ** 2 + ((y + .5 - cy) / (ry - 2.6)) ** 2
            if e <= 1 and ei > 1:
                k = 0 if y < cy - 3 else 1 if y < cy + 2 else 2
                if ei < 1.3: k = min(4, k + 1)  # inner edge shadow
                cv.set(x, y, LEATHER[k])
    for x in (9, 11, 13):  # punched holes along the bottom
        cv.set(x, 12, LEATHER[4])
    cv.rect(13, 11, 14, 13, None)
    # tongue end hanging out to the lower right
    for i, (x, y) in enumerate([(12, 12), (13, 13), (14, 14)]):
        cv.set(x, y, LEATHER[2]); cv.set(x, y - 1, LEATHER[1])
    # brass buckle on the left
    cv.rect(1, 5, 4, 10, BRASS[1]); cv.rect(2, 6, 3, 9, CLEAR)
    for y in range(5, 11): cv.set(4, y, BRASS[2])
    cv.set(1, 5, BRASS[0]); cv.set(1, 6, BRASS[0])
    cv.rect(2, 7, 4, 8, IRON[2])  # prong over the strap
    cv.set(2, 7, IRON[1])
    if sword:
        # scabbard hung from a frog, crossing the belt
        for i in range(11):
            x, y = 4 + i, 3 + i
            cv.set(x, y, BLACKL[1]); cv.set(x + 1, y, BLACKL[2]); cv.set(x, y + 1, BLACKL[3])
        cv.set(14, 13, IRON[1]); cv.set(15, 14, IRON[2]); cv.set(14, 14, IRON[3]); cv.set(15, 13, IRON[2])
        cv.rect(5, 5, 6, 6, LEATHER[1]); cv.set(7, 6, LEATHER[2]); cv.set(6, 7, LEATHER[2])  # frog loop
        cv.set(3, 2, IRON[1]); cv.set(4, 3, IRON[2]); cv.set(2, 1, IRON[2])  # throat locket
        cv.set(3, 1, BLACKL[4])  # the open mouth: empty scabbard, no hilt (M25)
    cv.outline()
    return cv

def icon_flask():
    cv = Canvas()
    thick_curve(cv, [(11.5, 4.0), (10.0, 8.5), (6.5, 11.5), (2.8, 12.6)], (3.1, 1.0), HORN)
    for x, y in [(9, 9), (10, 8), (8, 10), (11, 6), (11, 7)]:  # growth bands
        if cv.get(x, y)[3]: cv.set(x, y, HORN[3])
    for x, y in [(3, 12), (2, 12), (3, 13), (4, 12)]:  # dark horn tip
        if cv.get(x, y)[3]: cv.set(x, y, mul(HORN[4], .8))
    cv.rect(9, 1, 14, 3, BRASS[1]); cv.rect(9, 3, 14, 3, BRASS[2]); cv.set(9, 1, BRASS[0]); cv.set(10, 1, BRASS[0])
    cv.rect(11, 0, 12, 0, BRASS[2])  # spout
    cv.rect(4, 11, 5, 12, BRASS[2]); cv.set(4, 11, BRASS[1])  # tip ferrule
    for x, y in [(8, 2), (7, 3), (6, 4), (5, 5), (4, 6), (4, 7), (4, 8), (4, 9), (4, 10)]:  # carrying cord
        cv.set(x, y, CORD[1] if y < 6 else CORD[2])
    cv.outline()
    return cv

def icon_bandolier():
    cv = Canvas()
    sy = lambda x: round(1 + x * 0.55)
    for x in range(16):  # strap, top-left to bottom-right
        cv.set(x, sy(x) - 1, LEATHER[0]); cv.set(x, sy(x), LEATHER[1]); cv.set(x, sy(x) + 1, LEATHER[2])
    for x in range(1, 15, 3): cv.set(x, sy(x), LEATHER[0])  # stitching
    for bx in (1, 5, 9):  # turned-wood charges on cords, black caps
        ys = sy(bx + 1) + 2
        cv.set(bx + 1, ys, CORD[1])
        cv.rect(bx, ys + 1, bx + 2, ys + 1, BLACKL[1]); cv.set(bx, ys + 1, BLACKL[0])
        cv.rect(bx, ys + 2, bx + 2, ys + 5, WOOD[1])
        cv.rect(bx, ys + 2, bx, ys + 5, WOOD[0]); cv.rect(bx + 2, ys + 2, bx + 2, ys + 5, WOOD[3])
        cv.rect(bx, ys + 5, bx + 2, ys + 5, WOOD[2]); cv.set(bx + 1, ys + 3, WOOD[2])
    cv.rect(12, 10, 15, 14, LEATHER[1]); cv.rect(12, 10, 15, 10, LEATHER[0]); cv.rect(12, 11, 15, 11, LEATHER[3])
    cv.rect(15, 11, 15, 14, LEATHER[3]); cv.set(13, 12, BRASS[1])  # bullet bag with flap and toggle
    cv.outline()
    return cv

def icon_pouch():
    cv = Canvas()
    for y in range(4, 15):
        half = 5 if y < 12 else 5 - (y - 11)
        for x in range(8 - half, 8 + half):
            k = 1 if x < 6 else 2 if x < 11 else 3
            cv.set(x, y, LEATHER[k])
    cv.rect(3, 4, 12, 8, LEATHER[0]); cv.rect(3, 8, 12, 8, LEATHER[3])  # flap + its shadow
    for x in range(4, 12): cv.set(x, 9, LEATHER[3] if x in (4, 11) else cv.get(x, 9))
    cv.rect(7, 8, 8, 9, BRASS[1]); cv.set(7, 8, BRASS[0])  # toggle
    cv.rect(4, 2, 5, 3, LEATHER[2]); cv.rect(10, 2, 11, 3, LEATHER[2])  # belt loops
    for x in range(4, 12, 2): cv.set(x, 5, LEATHER[1])  # stitching on the flap
    cv.outline()
    return cv

def icon_purse():
    cv = Canvas()
    for y in range(7, 15):
        half = [3, 4, 5, 5, 5, 5, 4, 3][y - 7]
        for x in range(8 - half, 8 + half):
            k = 0 if x < 6 and y < 11 else 1 if x < 9 else 2 if x < 11 else 3
            cv.set(x, y, TAN[k])
    cv.rect(6, 5, 9, 6, TAN[1]); cv.set(6, 5, TAN[0]); cv.rect(5, 4, 10, 4, TAN[2])  # gathered neck + frill
    cv.rect(5, 6, 10, 6, CORD[2])  # drawstring
    for x, y in [(11, 7), (12, 8), (12, 9), (4, 7)]: cv.set(x, y, CORD[1])  # string tails
    cv.set(13, 10, BRASS[1])  # tassel bead
    cv.set(7, 9, TAN[2]); cv.set(8, 10, TAN[2]); cv.set(6, 12, TAN[2])  # folds
    cv.outline()
    return cv

def icon_sash():
    """A tied sash: a loop of cloth knotted at the bottom, two fringed tails hanging from the knot."""
    cv = Canvas()
    cx, cy, rx, ry = 8.0, 5.7, 6.2, 5.0
    for y in range(16):
        for x in range(16):
            e = ((x + .5 - cx) / rx) ** 2 + ((y + .5 - cy) / ry) ** 2
            ei = ((x + .5 - cx) / (rx - 3.0)) ** 2 + ((y + .5 - cy) / (ry - 3.0)) ** 2
            if e <= 1 and ei > 1:
                k = 0 if y < cy - 2.5 else 1 if y < cy + 1.5 else 2
                if ei < 1.25: k = 3  # inner edge in shadow
                cv.set(x, y, CLOTH[k])
    for x, y in [(4, 3), (11, 4), (3, 7), (12, 7)]: cv.set(x, y, CLOTH[2])  # folds in the cloth
    cv.rect(6, 9, 9, 11, CLOTH[1]); cv.rect(6, 9, 9, 9, CLOTH[0]); cv.set(7, 10, CLOTH[3]); cv.set(8, 11, CLOTH[3])  # knot
    for i, y in enumerate(range(12, 16)):  # tails splay out from the knot
        cv.set(6 - i // 2, y, CLOTH[1]); cv.set(7 - i // 2, y, CLOTH[2])
        cv.set(9 + i // 2, y, CLOTH[1]); cv.set(10 + i // 2, y, CLOTH[3])
    cv.set(5, 15, CLOTH[0]); cv.set(11, 15, CLOTH[0])  # fringe
    cv.outline(.6)
    return cv

# ---------------------------------------------------------------- model textures (UVs = KitModels.java)
def box(cv, u, v, w, h, d, fill, top=None, side=None):
    """Paint a model box's UV region: top/bottom (d deep), then -x side, front, +x side, back (h tall)."""
    top, side = top or fill, side or fill
    for x in range(w):
        for y in range(d): cv.set(u + d + x, v + y, top(x, y, w, d)); cv.set(u + d + w + x, v + y, top(x, y, w, d))
    for y in range(h):
        for x in range(d): cv.set(u + x, v + d + y, side(x, y, d, h)); cv.set(u + d + w + x, v + d + y, side(x, y, d, h))
        for x in range(w): cv.set(u + d + x, v + d + y, fill(x, y, w, h)); cv.set(u + 2 * d + w + x, v + d + y, fill(x, y, w, h))

R = random.Random(1526)
def grain(ramp, base=1, spread=1):
    return lambda x, y, w, h: ramp[max(0, min(len(ramp) - 1, base + (R.random() < .25) * spread - (R.random() < .12)))]
def solid(c):
    return lambda *a: c

def tex_belt(sword=False):
    cv = Canvas(64, 32)
    strap = lambda x, y, w, h: LEATHER[1] if y == 0 else LEATHER[2] if (x + y) % 5 else LEATHER[3]
    box(cv, 0, 0, 8, 1, 4, strap, top=grain(LEATHER, 1), side=strap)
    buckle = lambda x, y, w, h: BRASS[1] if (x in (0, w - 1) or y in (0, h - 1)) else LEATHER[2]
    box(cv, 0, 8, 2, 2, 1, lambda x, y, w, h: [BRASS[0], BRASS[2], BRASS[1], BRASS[3]][y * 2 + x], top=solid(BRASS[2]), side=solid(BRASS[3]))
    if sword:
        scab = lambda x, y, w, h: BLACKL[1] if x == 0 else BLACKL[2] if y % 3 else BLACKL[3]
        box(cv, 0, 12, 1, 9, 2, scab, top=solid(BLACKL[4]), side=scab)  # dark top = empty mouth
        box(cv, 8, 12, 1, 1, 2, solid(IRON[1]), side=solid(IRON[2]))
        frog = lambda x, y, w, h: LEATHER[1] if y == 0 else LEATHER[2]
        box(cv, 16, 12, 1, 2, 2, frog, side=frog)
        # throat locket: an iron band round the mouth; its top face is the open mouth (dark), no hilt (M25)
        box(cv, 24, 12, 1, 1, 2, solid(IRON[1]), top=solid(BLACKL[4]), side=solid(IRON[2]))
    return cv

def tex_flask():
    cv = Canvas(32, 32)
    box(cv, 0, 0, 1, 2, 1, solid(CORD[1]), side=solid(CORD[2]))
    box(cv, 0, 4, 1, 1, 1, solid(BRASS[1]), top=solid(BRASS[0]), side=solid(BRASS[2]))
    hornf = lambda x, y, w, h: HORN[0] if y == 0 else HORN[2] if y == 2 else HORN[1] if x else HORN[0]
    box(cv, 0, 8, 2, 4, 2, hornf, top=solid(BRASS[1]), side=lambda x, y, w, h: HORN[2] if y == 2 else HORN[1])
    box(cv, 10, 0, 1, 2, 1, lambda x, y, w, h: HORN[2] if y == 0 else HORN[3], top=solid(HORN[3]))
    return cv

def tex_bandolier():
    cv = Canvas(64, 32)
    strap = lambda x, y, w, h: LEATHER[1] if x == 0 else LEATHER[2] if y % 4 else LEATHER[3]
    box(cv, 0, 0, 2, 16, 1, strap, side=solid(LEATHER[3]))
    box(cv, 8, 0, 2, 16, 1, strap, side=solid(LEATHER[3]))
    box(cv, 16, 0, 2, 1, 9, strap, top=lambda x, y, w, h: LEATHER[1] if x == 0 else LEATHER[2], side=solid(LEATHER[3]))
    bottle = lambda x, y, w, h: BLACKL[1] if y == 0 else WOOD[1]
    box(cv, 0, 20, 1, 2, 1, bottle, top=solid(BLACKL[2]), side=lambda x, y, w, h: BLACKL[2] if y == 0 else WOOD[2])
    bag = lambda x, y, w, h: LEATHER[1] if y == 0 else BRASS[1] if (x, y) == (1, 1) else LEATHER[2]
    box(cv, 8, 20, 3, 3, 2, bag, top=solid(LEATHER[2]), side=solid(LEATHER[3]))
    return cv

def tex_pouch():
    cv = Canvas(32, 32)
    face = lambda x, y, w, h: LEATHER[1] if y == 0 else BRASS[1] if (x, y) == (1, 1) else LEATHER[3] if y == 1 else LEATHER[2]
    box(cv, 0, 0, 3, 3, 1, face, top=solid(LEATHER[1]), side=solid(LEATHER[3]))
    box(cv, 10, 0, 1, 1, 1, solid(LEATHER[2]))
    return cv

def tex_purse():
    cv = Canvas(32, 32)
    box(cv, 0, 0, 1, 1, 1, solid(CORD[2]), top=solid(TAN[1]))
    box(cv, 0, 4, 2, 2, 2, lambda x, y, w, h: TAN[1] if (x + y) % 3 else TAN[2], top=solid(TAN[1]), side=solid(TAN[2]))
    box(cv, 10, 0, 2, 2, 1, lambda x, y, w, h: CORD[1] if x == 0 else CORD[2])
    return cv

def tex_sash():
    cv = Canvas(64, 32)
    band = lambda x, y, w, h: CLOTH[0] if x == 0 else CLOTH[3] if x == w - 1 else CLOTH[1 + (y % 3 == 0)]
    box(cv, 0, 0, 3, 16, 1, band, side=solid(CLOTH[3]))
    box(cv, 8, 0, 3, 16, 1, band, side=solid(CLOTH[3]))
    box(cv, 16, 0, 3, 1, 9, band, top=lambda x, y, w, h: CLOTH[0] if x == 0 else CLOTH[2] if x == w - 1 else CLOTH[1], side=solid(CLOTH[3]))
    waist = lambda x, y, w, h: CLOTH[0] if y == 0 else CLOTH[3] if y == h - 1 else CLOTH[1] if (x + y) % 4 else CLOTH[2]
    box(cv, 0, 20, 8, 3, 4, waist, side=waist)
    box(cv, 40, 0, 2, 2, 1, lambda x, y, w, h: CLOTH[1] if (x + y) % 2 else CLOTH[2], side=solid(CLOTH[3]))
    tail = lambda x, y, w, h: CLOTH[0] if y == h - 1 else CLOTH[1] if y % 2 else CLOTH[2]
    box(cv, 40, 4, 1, 6, 1, tail, side=tail)
    return cv


# ---------------------------------------------------------------- ordnance icons (MM-209..212)
CLAY = [hx(0xD08A5A), hx(0xB06D42), hx(0x8E5332), hx(0x6A3B22), hx(0x452515)]     # red earthenware
GREYPOT = [hx(0xC8C3B8), hx(0xA39E93), hx(0x807B71), hx(0x5E5A52), hx(0x3E3B36)]  # grey stoneware
FIRE = [hx(0xFFF6C8), hx(0xFFD94A), hx(0xFF9A1F), hx(0xE0501A), hx(0x9A2A10)]
SMOKEC = [hx(0xE8E8E8), hx(0xC6C6C6), hx(0x9E9E9E)]
RED = [hx(0xE0504A), hx(0xB83430), hx(0x8A2220), hx(0x5E1614)]

def ball(cv, cx, cy, r, ramp):
    """A shaded sphere lit from the top-left, with a one-pixel highlight."""
    for y in range(16):
        for x in range(16):
            dx, dy = x + .5 - cx, y + .5 - cy
            d = math.hypot(dx, dy)
            if d <= r:
                lit = -(dx + dy) / (1.414 * r)          # 1 = top-left rim, -1 = bottom-right
                k = 0 if lit > .55 else 1 if lit > .1 else 2 if lit > -.35 else 3 if lit > -.75 else 4
                cv.set(x, y, ramp[k])

def icon_grenade():
    cv = Canvas()
    ball(cv, 7.5, 9.5, 5.6, [hx(0x6A6E78), hx(0x4A4D55), hx(0x34363C), hx(0x24252A), hx(0x16171A)])
    cv.set(5, 7, hx(0xA8ACB6)); cv.set(6, 6, hx(0x8A8E98))                       # glint on the black iron
    cv.rect(6, 3, 9, 4, IRON[3]); cv.rect(6, 3, 9, 3, IRON[2]); cv.set(6, 3, IRON[1])  # touch-hole plug
    for x, y in [(9, 2), (10, 1), (11, 1), (12, 2)]: cv.set(x, y, CORD[2])        # fuse cord
    cv.set(13, 1, FIRE[2]); cv.set(13, 2, FIRE[1]); cv.set(14, 1, FIRE[1]); cv.set(13, 0, FIRE[0])  # the spark
    cv.outline()
    cv.set(14, 0, FIRE[1]); cv.set(15, 2, FIRE[2])                                 # loose sparks (no outline)
    return cv

def pot(cv, ramp):
    ball(cv, 7.5, 10.0, 5.2, ramp)
    cv.rect(5, 3, 10, 5, ramp[2]); cv.rect(5, 3, 10, 3, ramp[1]); cv.rect(5, 3, 5, 5, ramp[1])  # neck
    cv.rect(4, 3, 11, 3, ramp[1]); cv.set(4, 3, ramp[0])                                         # lip
    for x in range(3, 13): cv.set(x, 9, CORD[2] if x % 2 else CORD[1])                           # binding cord

def icon_fire_pot():
    cv = Canvas()
    pot(cv, CLAY)
    cv.rect(6, 1, 9, 2, CLOTH[2]); cv.set(6, 1, CLOTH[1]); cv.set(9, 2, CLOTH[3])                # rag
    cv.outline()
    for x, y, k in [(7, 0, 1), (8, 0, 2), (6, 0, 2), (9, 1, 2), (10, 0, 3), (5, 1, 3)]: cv.set(x, y, FIRE[k])
    return cv

def icon_smoke_pot():
    cv = Canvas()
    pot(cv, GREYPOT)
    cv.rect(7, 2, 8, 2, BLACKL[1])                                                                # pitch seal
    cv.outline()
    for x, y, k in [(9, 1, 1), (10, 0, 0), (11, 1, 2), (12, 0, 1), (8, 1, 2), (13, 1, 2)]: cv.set(x, y, SMOKEC[k])
    return cv

def icon_signal_star():
    cv = Canvas()
    # twisted red paper cartridge, upright, with the star's bright face at the top
    cv.rect(5, 6, 10, 13, RED[1]); cv.rect(5, 6, 5, 13, RED[0]); cv.rect(10, 6, 10, 13, RED[2])
    for y in (8, 11): cv.rect(5, y, 10, y, RED[2])                                                # paper folds
    cv.rect(6, 14, 9, 14, RED[2]); cv.set(7, 15, RED[3]); cv.set(8, 15, RED[3])                 # twisted tail
    ball(cv, 8.0, 4.5, 3.2, [FIRE[0], FIRE[0], FIRE[1], FIRE[2], FIRE[3]])
    cv.outline(0.75)
    for x, y in [(2, 3), (13, 2), (12, 6), (3, 7)]: cv.set(x, y, FIRE[1])                        # glints
    return cv

def icon_signal_pistol():
    cv = Canvas()
    # wheellock signal pistol: wooden stock curving down to a ball butt (left), short iron barrel up-right, brass bell
    thick_curve(cv, [(8.5, 8.0), (5.5, 9.5), (3.5, 11.5), (2.6, 13.4)], (1.7, 2.1), WOOD)
    ball(cv, 2.8, 13.6, 2.0, [BRASS[0], BRASS[1], BRASS[2], BRASS[3], BRASS[4]])                 # pommel
    thick_curve(cv, [(6.5, 8.5), (12.0, 4.5)], (1.3, 1.3), IRON)                                    # barrel
    cv.rect(12, 1, 14, 6, BRASS[1]); cv.rect(12, 1, 14, 1, BRASS[0]); cv.rect(14, 2, 14, 6, BRASS[2]); cv.set(15, 1, BRASS[2])
    cv.set(15, 2, BRASS[3]); cv.rect(13, 2, 13, 5, BLACKL[2])                                       # bell mouth + bore
    ball(cv, 7.5, 9.0, 1.4, IRON)                                                                   # the wheel
    cv.set(7, 9, BLACKL[1])
    cv.set(7, 11, IRON[3]); cv.set(8, 12, IRON[3]); cv.set(9, 11, IRON[3])                         # trigger guard
    cv.outline()
    return cv

# ---------------------------------------------------------------- data
def write(p, obj):
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(obj, indent=2) + '\n')

def item_ref(i):
    return {'tag': i[1:]} if i.startswith('#') else {'item': i}

def shaped(name, pattern, key, result=None, group=None, count=1):
    r = {'type': 'minecraft:crafting_shaped', 'category': 'equipment', 'pattern': pattern,
         'key': {k: item_ref(v) for k, v in key.items()}, 'result': {'id': f'{MOD}:{result or name}', 'count': count}}
    if group: r['group'] = group
    return name, r

def shapeless(name, ings, result=None, group=None):
    r = {'type': 'minecraft:crafting_shapeless', 'category': 'equipment', 'ingredients': [item_ref(i) for i in ings],
         'result': {'id': f'{MOD}:{result or name}', 'count': 1}}
    if group: r['group'] = group
    return name, r

def unlock(rid, trigger):
    cond = {'items': trigger}  # an item id or '#tag'
    return {'parent': 'minecraft:recipes/root',
            'criteria': {'has_item': {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [cond]}},
                         'has_the_recipe': {'trigger': 'minecraft:recipe_unlocked', 'conditions': {'recipe': f'{MOD}:{rid}'}}},
            'requirements': [['has_item', 'has_the_recipe']], 'rewards': {'recipes': [f'{MOD}:{rid}']}}

def main():
    icons = {'leather_belt': icon_belt(), 'sword_belt': icon_belt(True), 'powder_flask': icon_flask(),
             'bandolier': icon_bandolier(), 'shot_pouch': icon_pouch(), 'purse': icon_purse(),
             'grenade': icon_grenade(), 'fire_pot': icon_fire_pot(), 'smoke_pot': icon_smoke_pot(),
             'signal_pistol': icon_signal_pistol(), 'signal_star': icon_signal_star()}
    sash = icon_sash()
    for c in COLORS:
        cv = Canvas(); cv.px = [[tint(p, DYE[c]) if p[3] else p for p in row] for row in sash.px]
        icons[f'{c}_sash'] = cv
    for n, cv in icons.items():
        p = A / 'textures/item' / f'{n}.png'; p.parent.mkdir(parents=True, exist_ok=True); cv.img().save(p)
        write(A / 'models/item' / f'{n}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{MOD}:item/{n}'}})
    ents = {'leather_belt': tex_belt(), 'sword_belt': tex_belt(True), 'powder_flask': tex_flask(), 'bandolier': tex_bandolier(),
            'shot_pouch': tex_pouch(), 'purse': tex_purse(), 'sash': tex_sash()}
    for n, cv in ents.items():
        p = A / 'textures/entity' / f'{n}.png'; p.parent.mkdir(parents=True, exist_ok=True); cv.img().save(p)

    lang = {'itemGroup.pikeshot_kit': 'Pike & Shot Kit', 'curios.identifier.hip': 'Hip',
            'item.tradewind_pike_and_shot.leather_belt': 'Leather Belt', 'item.tradewind_pike_and_shot.sword_belt': 'Sword Belt with Frog',
            'item.tradewind_pike_and_shot.powder_flask': 'Powder Flask', 'item.tradewind_pike_and_shot.bandolier': 'Bandolier of Twelve Apostles',
            'item.tradewind_pike_and_shot.shot_pouch': 'Shot Pouch', 'item.tradewind_pike_and_shot.purse': 'Purse',
            'tooltip.tradewind_pike_and_shot.pouch': '%s/%s stacks (right-click to fill or empty)',
            'tooltip.tradewind_pike_and_shot.refill': 'Worn: tops up your ammo when your gun runs dry',
            'item.tradewind_pike_and_shot.grenade': 'Hand Grenade', 'item.tradewind_pike_and_shot.fire_pot': 'Fire Pot',
            'item.tradewind_pike_and_shot.smoke_pot': 'Smoke Pot', 'item.tradewind_pike_and_shot.signal_pistol': 'Signal Pistol',
            'item.tradewind_pike_and_shot.signal_star': 'Signal Star',
            'tooltip.tradewind_pike_and_shot.grenade': 'Throw: the fuse burns about 3 seconds, then it bursts',
            'tooltip.tradewind_pike_and_shot.fire_pot': 'Throw: breaks and sets fire around where it lands',
            'tooltip.tradewind_pike_and_shot.smoke_pot': 'Throw: stands a wall of smoke across your throw; mobs cannot see through it',
            'tooltip.tradewind_pike_and_shot.signal_pistol': 'Fires a signal star (in your inventory) high into the air; it burns and lights the ground',
            'message.tradewind_pike_and_shot.no_star': 'No signal star',
            'entity.tradewind_pike_and_shot.grenade': 'Hand Grenade', 'entity.tradewind_pike_and_shot.fire_pot': 'Fire Pot',
            'entity.tradewind_pike_and_shot.smoke_pot': 'Smoke Pot', 'entity.tradewind_pike_and_shot.smoke_curtain': 'Smoke Curtain',
            'entity.tradewind_pike_and_shot.flare': 'Signal Star'}
    for c in COLORS:
        lang[f'item.pikeshot_kit.{c}_sash'] = ' '.join(w.capitalize() for w in c.split('_')) + " Officer's Sash"
    write(A / 'lang/en_us.json', lang)

    # Recipes (bone stands in for horn). Unlock trigger = the one ingredient that marks the recipe's intent.
    recipes = [
        (shaped('leather_belt', ['LNL'], {'L': 'minecraft:leather', 'N': 'minecraft:iron_nugget'}), 'minecraft:leather'),
        (shapeless('sword_belt', [f'{MOD}:leather_belt', 'minecraft:leather', 'minecraft:iron_nugget']), f'{MOD}:leather_belt'),
        (shaped('powder_flask', [' NS', ' B ', 'B  '], {'N': 'minecraft:gold_nugget', 'S': 'minecraft:string', 'B': 'minecraft:bone'}), 'minecraft:bone'),
        (shaped('bandolier', ['L S', 'TLT', 'S L'], {'L': 'minecraft:leather', 'S': 'minecraft:stick', 'T': 'minecraft:string'}), 'minecraft:gunpowder'),
        (shaped('shot_pouch', [' T ', 'L L', ' L '], {'T': 'minecraft:string', 'L': 'minecraft:leather'}), 'minecraft:leather'),
        # string over leather alone is VanillaBackport's bundle (it shadowed the bundle); the gold nugget makes it a purse
        (shaped('purse', ['T', 'L', 'N'], {'T': 'minecraft:string', 'L': 'minecraft:leather', 'N': 'minecraft:gold_nugget'}), 'minecraft:leather'),
        # Ordnance (MM-209..212). Gunpowder in the middle of each; the string is the fuse.
        (shaped('grenade', [' T ', 'NGN', ' N '], {'T': 'minecraft:string', 'N': 'minecraft:iron_nugget', 'G': 'minecraft:gunpowder'}), 'minecraft:gunpowder'),
        (shaped('fire_pot', [' W ', 'CGC', ' K '], {'W': '#minecraft:wool', 'C': 'minecraft:clay_ball', 'G': 'minecraft:gunpowder', 'K': '#minecraft:coals'}), 'minecraft:gunpowder'),
        (shaped('smoke_pot', [' T ', 'CGC', ' F '], {'T': 'minecraft:string', 'C': 'minecraft:clay_ball', 'G': 'minecraft:gunpowder', 'F': 'minecraft:fern'}), 'minecraft:gunpowder'),
        (shaped('signal_star', ['D', 'G', 'P'], {'D': 'minecraft:glowstone_dust', 'G': 'minecraft:gunpowder', 'P': 'minecraft:paper'}, count=2), 'minecraft:gunpowder'),
        (shaped('signal_pistol', ['I  ', 'IIF', ' W '], {'I': 'minecraft:iron_ingot', 'F': 'minecraft:flint', 'W': '#minecraft:planks'}), 'minecraft:gunpowder'),
    ]
    for c in COLORS:
        # shaped, wool over wool over string: the shapeless form also matched another mod's red bandana row (W S W)
        recipes.append((shaped(f'{c}_sash', ['W', 'W', 'T'], {'W': f'minecraft:{c}_wool', 'T': 'minecraft:string'}, group='sash'), f'minecraft:{c}_wool'))
        recipes.append((shapeless(f'{c}_sash_dye', [f'#{MOD}:sashes', f'minecraft:{c}_dye'], result=f'{c}_sash', group='sash_dye'), f'#{MOD}:sashes'))
    for (rid, r), trig in recipes:
        write(D / MOD / 'recipe' / f'{rid}.json', r)
        write(D / MOD / 'advancement/recipes/equipment' / f'{rid}.json', unlock(rid, trig))

    opt = lambda i: {'id': i, 'required': False}
    sashes = [f'{MOD}:{c}_sash' for c in COLORS]
    write(D / MOD / 'tags/item/sashes.json', {'values': sashes})
    write(D / MOD / 'tags/item/firearms.json', {'values': [opt(f'medieval_boomsticks:{g}') for g in ('arquebus', 'handgonne', 'spikedhandgonne')]
                                                + [opt(f'musketmod:{g}') for g in ('musket', 'musket_with_bayonet', 'musket_with_scope', 'blunderbuss', 'pistol')]
                                                + [opt(i) for i in ('pirates_n_ships:pistol', 'pirates_n_ships:musket',
                                                                    'thirtyyearswar:baroque_matchlock_musket', 'thirtyyearswar:baroque_wheellock_pistol',
                                                                    'irons_artifice:flintlock', 'irons_artifice:musket', 'irons_artifice:arquebus',
                                                                    'irons_artifice:blunderbuss', 'siegeworks:arquebus')]})  # arms-handling 0.1.0 additions
    write(D / MOD / 'tags/item/ordnance.json', {'values': [f'{MOD}:grenade', f'{MOD}:fire_pot', f'{MOD}:smoke_pot']})
    write(D / MOD / 'tags/item/shot.json', {'values': [opt('medieval_boomsticks:round_ball'), opt('musketmod:cartridge')]})
    write(D / 'curios/tags/item/belt.json', {'values': [f'{MOD}:leather_belt', f'{MOD}:sword_belt'] + sashes})
    write(D / 'curios/tags/item/hip.json', {'values': [f'{MOD}:powder_flask', f'{MOD}:shot_pouch', f'{MOD}:purse']})
    write(D / 'curios/tags/item/back.json', {'values': [f'{MOD}:bandolier']})
    write(D / 'curios/tags/item/body.json', {'values': sashes})
    write(D / MOD / 'curios/slots/hip.json', {'size': 3, 'order': 185, 'icon': 'curios:slot/empty_belt_slot'})
    write(D / MOD / 'curios/entities/pikeshot_kit.json', {'entities': ['player'], 'slots': ['belt', 'hip', 'back', 'body']})

    if '--sheet' in sys.argv:
        out = sys.argv[sys.argv.index('--sheet') + 1]
        names = list(icons) ; s = 12
        ew = sum(cv.w * 4 + 8 for cv in ents.values())
        sheet = Image.new('RGBA', (max(8 * 16 * s, ew), 16 * s * ((len(names) + 7) // 8) + 32 * 4 + 16), (40, 40, 46, 255))
        for i, n in enumerate(names):
            sheet.alpha_composite(icons[n].img().resize((16 * s, 16 * s), Image.NEAREST), ((i % 8) * 16 * s, (i // 8) * 16 * s))
        y0 = 16 * s * ((len(names) + 7) // 8) + 16; x = 0
        for n, cv in ents.items():
            im = cv.img().resize((cv.w * 4, cv.h * 4), Image.NEAREST); sheet.alpha_composite(im, (x, y0)); x += cv.w * 4 + 8
        sheet.save(out)
        print(out)

if __name__ == '__main__':
    main()
