"""Titan species sprite generator: 12 species x 8 forms on the 64x40 titan rig.

Output: forms.json (parts -> run-length rows, palette slots, anchors) + sheet.png for QA.
Ink slots: K outline/pupils, B body, S body shade, L body light, D detail dark, W detail light,
M branch mark, E eye (defaults to K).
"""
import json, math, struct, zlib, sys

CX = 31.5  # sprite centre between px 31 and 32
FOOT = 33  # last filled leg row; outline lands on 34 like the current titan, ground at 35.2
STAGES = ["HATCHLING", "JUVENILE", "ADULT", "TITAN"]
BRANCHES = ["POWER", "ENGINE", "FLOW"]
MARK = {"POWER": "#E0533D", "ENGINE": "#4C9BE8", "FLOW": "#3FBF8F", None: "#9A9A9A"}
STEADFAST = "#F2C14E"

# stage base dims: body w, body h, leg h, leg w
DIMS = {"HATCHLING": (12, 10, 2, 3), "JUVENILE": (16, 13, 3, 3), "ADULT": (21, 15, 4, 4), "TITAN": (25, 18, 4, 5)}


class C:
    def __init__(s):
        s.p = {}

    def put(s, x, y, ink, part):
        x, y = int(x), int(y)
        if 0 <= x < 64 and 0 <= y < 40:
            s.p[(x, y)] = [ink, part]

    def ell(s, cx, cy, rx, ry, ink, part):
        for y in range(int(cy - ry) - 1, int(cy + ry) + 2):
            for x in range(int(cx - rx) - 1, int(cx + rx) + 2):
                if ((x + .5 - cx) / rx) ** 2 + ((y + .5 - cy) / ry) ** 2 <= 1.0:
                    s.put(x, y, ink, part)

    def rect(s, x, y, w, h, ink, part):
        for yy in range(int(y), int(y + h)):
            for xx in range(int(x), int(x + w)):
                s.put(xx, yy, ink, part)

    def rrect(s, x, y, w, h, r, ink, part):
        for yy in range(int(y), int(y + h)):
            for xx in range(int(x), int(x + w)):
                dx = max(x + r - xx - .5, xx + .5 - (x + w - r), 0)
                dy = max(y + r - yy - .5, yy + .5 - (y + h - r), 0)
                if dx * dx + dy * dy <= r * r:
                    s.put(xx, yy, ink, part)

    def poly(s, pts, ink, part):
        ys = [p[1] for p in pts]
        for y in range(int(min(ys)), int(max(ys)) + 1):
            for x in range(0, 64):
                if inside(x + .5, y + .5, pts):
                    s.put(x, y, ink, part)

    def line(s, x0, y0, x1, y1, ink, part):
        n = int(max(abs(x1 - x0), abs(y1 - y0))) + 1
        for i in range(n):
            t = i / max(n - 1, 1)
            s.put(round(x0 + (x1 - x0) * t), round(y0 + (y1 - y0) * t), ink, part)

    def mirror(s, fn):
        """Run fn(sign) for both sides."""
        fn(-1); fn(1)


def inside(x, y, pts):
    c = False
    j = len(pts) - 1
    for i in range(len(pts)):
        xi, yi = pts[i]; xj, yj = pts[j]
        if (yi > y) != (yj > y) and x < (xj - xi) * (y - yi) / (yj - yi) + xi:
            c = not c
        j = i
    return c


def shade(c, part="HEAD"):
    """Light top-left, shade bottom-right, on body fill only."""
    out = {}
    for (x, y), (ink, pt) in c.p.items():
        if ink != "B":
            continue
        filled = lambda a, b: (a, b) in c.p
        if not filled(x + 1, y) or not filled(x, y + 1) or not filled(x + 1, y + 1):
            out[(x, y)] = "S"
        elif not filled(x - 1, y - 1) or not filled(x, y - 1):
            out[(x, y)] = "L"
    for k, v in out.items():
        c.p[k][0] = v


def outline(c):
    add = {}
    for (x, y), (ink, pt) in c.p.items():
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            q = (x + dx, y + dy)
            if q not in c.p and 0 <= q[0] < 64 and 0 <= q[1] < 40:
                add.setdefault(q, pt)
    for q, pt in add.items():
        c.p[q] = ["K", pt]


# ─── species ────────────────────────────────────────────────────────────────────────────

def body_round(c, g):
    c.ell(CX, g.top + g.bh / 2, g.bw / 2, g.bh / 2, "B", "HEAD")

def body_box(c, g):
    c.rrect(CX - g.bw / 2, g.top, g.bw, g.bh, max(2, g.bw // 6), "B", "HEAD")

def body_kettle(c, g):
    c.ell(CX, g.top + g.bh * .55, g.bw / 2, g.bh * .55, "B", "HEAD")
    c.rect(CX - g.bw * .35, g.top + g.bh * .6, g.bw * .7, g.bh * .4, "B", "HEAD")

def body_drop(c, g):
    c.ell(CX, g.top + g.bh * .62, g.bw / 2, g.bh * .38, "B", "HEAD")
    c.poly([(CX - g.bw * .42, g.top + g.bh * .5), (CX + g.bw * .42, g.top + g.bh * .5), (CX + 1, g.top), (CX - 1, g.top)], "B", "HEAD")


def iron_cub(c, g):
    r = max(2, g.bw / 7)
    c.mirror(lambda s: c.ell(CX + s * g.bw * .32, g.top + 1, r, r, "B", "HEAD"))
    body_round(c, g)
    c.mirror(lambda s: c.ell(CX + s * g.bw * .32, g.top + 1, r * .5, r * .5, "W", "HEAD") if r >= 2.5 else None)
    c.ell(CX, g.eye + g.bh * .26, g.bw * .2, g.bh * .14 + .6, "W", "HEAD")
    c.rect(CX - 1, g.eye + 2, 2, 1, "K", "HEAD")


def chalk_sprite(c, g):
    body_drop(c, g)
    # chalk smudge handprint on belly
    c.ell(CX, g.top + g.bh * .75, g.bw * .18, g.bh * .1 + .5, "W", "HEAD")
    if g.branch == "POWER":
        c.mirror(lambda s: c.ell(CX + s * (g.bw / 2 - 1), g.top + g.bh * .62, 1.8 + g.big * .5, 1.8 + g.big * .5, "B", "HEAD"))
    if g.branch == "ENGINE":
        for i in range(3):
            c.rect(CX - g.bw / 2 - 2 - i, g.top + g.bh * .45 + i * 3, 2 + i, 1, "D", "HEAD")
    if g.branch == "FLOW":
        for i in range(int(g.bw)):
            x = CX - g.bw / 2 + i
            c.put(x, g.top + g.bh + (i % 4 == 0), "B", "HEAD")


def rope_hare(c, g):
    eh = min(g.bh * .85, g.top - (7 if g.branch == "ENGINE" else 3))
    def ear(s):
        x = CX + s * g.bw * .2 - 1
        c.rrect(x, g.top - eh + 2, 3, eh, 1, "B", "HEAD")
        c.rect(x + 1, g.top - eh + 4, 1, eh - 4, "W", "HEAD")
        c.rect(x, g.top - eh + 1, 3, 2, "D", "HEAD")  # rope handles
    c.mirror(ear)
    body_round(c, g)
    c.ell(CX, g.eye + g.bh * .25, g.bw * .16, g.bh * .1 + .5, "W", "HEAD")
    c.rect(CX - .5, g.eye + 2, 1, 1, "M" if g.branch else "D", "HEAD")
    if g.branch == "ENGINE":
        y0 = g.top - eh + 1
        for i in range(-8, 9):
            c.put(CX + i * g.bw * .2 / 8 * 1.2, y0 - 2 - (1 - (i / 8) ** 2) * 2, "D", "HEAD")
    if g.branch == "POWER":
        c.mirror(lambda s: c.line(CX + s * g.bw / 2, g.top + g.bh * .6, CX + s * min(g.bw / 2 + 2, 15), g.top + g.bh * .9, "D", "HEAD"))


def roller_pup(c, g):
    def ear(s):
        c.rrect(CX + s * g.bw * .5 - (3 if s > 0 else 0) - s * 1, g.top + 1, 3, g.bh * .5, 1, "D", "HEAD")
    body_box(c, g)
    for yy in range(int(g.top + 3), int(g.top + g.bh), 3):
        for xx in range(int(CX - g.bw / 2), int(CX + g.bw / 2)):
            if (xx, yy) in c.p and c.p[(xx, yy)][0] == "B":
                c.p[(xx, yy)][0] = "S"
    c.mirror(ear)
    c.ell(CX, g.eye + g.bh * .22, g.bw * .17, g.bh * .1 + .6, "W", "HEAD")
    c.rect(CX - 1, g.eye + 1, 2, 1, "K", "HEAD")
    if g.branch == "FLOW":
        c.line(CX + g.bw / 2, g.top + g.bh * .6, CX + g.bw / 2 + 2, g.top + g.bh * .2, "D", "HEAD")


def plate_tortoise(c, g):
    sw = min(g.bw + 4, 30)
    c.ell(CX, g.top + g.bh * .45, sw / 2, g.bh * .45, "D", "HEAD")
    for i, r in enumerate([.75, .5, .25]):
        c.ell(CX, g.top + g.bh * .45, sw / 2 * r, g.bh * .45 * r, "W" if i % 2 == 0 else "D", "HEAD")
    c.rect(CX - sw / 2, g.top + g.bh * .45, sw, g.bh * .12 + 1, "D", "HEAD")
    c.ell(CX, g.top + g.bh * .72, g.bw * .36, g.bh * .3, "B", "HEAD")
    if g.branch == "POWER":
        c.rect(CX - 1, g.top - 3, 2, 3, "M", "HEAD"); c.rect(CX - 4, g.top - 4, 8, 1, "D", "HEAD")
    if g.branch == "FLOW":
        c.mirror(lambda s: c.ell(CX + s * sw * .45, g.top + g.bh * .2, 2, 2, "M", "HEAD"))


def box_frog(c, g):
    c.rrect(CX - g.bw / 2, g.top + 2, g.bw, g.bh - 2, 2, "B", "HEAD")
    r = max(2, g.bw / 7)
    c.mirror(lambda s: c.ell(CX + s * g.bw * .3, g.top + 2, r + .5, r, "B", "HEAD"))
    c.mirror(lambda s: c.ell(CX + s * g.bw * .3, g.top + 2, r - .3, r - .8, "W", "HEAD"))
    c.rect(CX - g.bw * .3, g.top + g.bh * .62, g.bw * .6, 1, "K", "HEAD")
    c.rect(CX - g.bw / 2 + 1, g.top + g.bh - 3, g.bw - 2, 2, "D", "HEAD")  # the plyo box edge it squats on
    if g.branch == "FLOW":
        c.mirror(lambda s: c.line(CX + s * g.bw / 2, g.top + g.bh - 2, min(46, CX + s * (g.bw / 2 + 3)) if s > 0 else max(17, CX + s * (g.bw / 2 + 3)), g.top + g.bh - 1, "B", "HEAD"))


def sandbag_badger(c, g):
    body_kettle(c, g)
    c.rect(CX - 2, g.top - 2, 4, 3, "D", "HEAD")  # the sack's tie
    c.mirror(lambda s: c.put(CX + s * 3 - .5, g.top - 3, "D", "HEAD"))
    c.mirror(lambda s: c.rect(CX + s * g.bw * .22 - 1.5, g.top + 2, 3, g.bh * .45, "D", "HEAD"))
    c.rect(CX - 1, g.top + 2, 2, g.bh * .5, "W", "HEAD")
    if g.branch == "ENGINE":
        c.mirror(lambda s: c.rect(CX + s * (g.bw * .5) - (2 if s > 0 else 0) , g.top + g.bh * .45, 2, g.bh * .45, "M", "HEAD"))


def kettle_ram(c, g):
    body_kettle(c, g)
    hr = g.bw * .38
    for a in range(0, 181, 4):
        t = math.radians(a)
        for d in (0, .9):
            c.put(CX + math.cos(t) * (hr - d), g.top + 2 - math.sin(t) * (hr * .7 - d), "W", "HEAD")
    c.mirror(lambda s: c.ell(CX + s * g.bw * .45, g.top + g.bh * .3, 2 + g.big * .5, 2 + g.big * .5, "W", "HEAD"))
    c.ell(CX, g.eye + g.bh * .27, g.bw * .17, g.bh * .1 + .6, "L", "HEAD")
    if g.branch == "FLOW":
        c.mirror(lambda s: c.ell(CX + s * g.bw * .45, g.top + g.bh * .3, 1, 1, "M", "HEAD"))


def sled_ox(c, g):
    def horn(s):
        x0 = CX + s * min(g.bw * .34, 9)
        hl = min(3 + g.big * 2, 14.5 - min(g.bw * .34, 9) - 1)
        c.line(x0, g.top + 2, x0 + s * hl, g.top + 1, "W", "HEAD")
        c.line(x0 + s * hl, g.top + 1, x0 + s * (hl + 1), g.top - 2, "W", "HEAD")
        c.line(x0, g.top + 3, x0 + s * hl, g.top + 2, "W", "HEAD")
    c.mirror(horn)
    body_box(c, g)
    c.rect(CX - g.bw / 2, g.top + g.bh * .72, g.bw, 2, "D", "HEAD")  # the harness
    c.ell(CX, g.eye + g.bh * .25, g.bw * .2, g.bh * .12 + .6, "W", "HEAD")
    c.mirror(lambda s: c.put(CX + s * 1.5, g.eye + 3, "K", "HEAD"))


def barbell_drake(c, g):
    def wing(s):
        x0 = CX + s * g.bw * .3
        c.poly([(x0, g.top + 2), (x0 + s * min(g.bw * .38 + 1, 14.5 - g.bw * .3), g.top - 1), (x0 + s * min(g.bw * .38, 13.5 - g.bw * .3), g.top + g.bh * .7), (x0, g.top + g.bh * .6)], "S", "HEAD")
    c.mirror(wing)
    body_round(c, g)
    c.ell(CX, g.top + g.bh * .78, g.bw * .22, g.bh * .18, "W", "HEAD")
    c.mirror(lambda s: c.line(CX + s * 3, g.top + 1, CX + s * 4, g.top - 2, "W", "HEAD"))
    # the bar it carries for a spine, plates at the ends
    by = g.top + g.bh * .35
    half = min(g.bw / 2 + 3, 15)
    c.rect(CX - half, by, 2 * half, 1, "D", "HEAD")
    for x in (CX - half, CX + half - 2):
        c.rect(x, by - 2 - g.big, 2, 5 + g.big * 2, "M" if g.branch else "D", "HEAD")


def metronome_mantis(c, g):
    nw = g.bw * .55
    c.rrect(CX - nw / 2, g.top + g.bh * .4, nw, g.bh * .6, 2, "B", "HEAD")
    c.poly([(CX - g.bw * .5, g.top), (CX + g.bw * .5, g.top), (CX + 1, g.top + g.bh * .5), (CX - 1, g.top + g.bh * .5)], "B", "HEAD")
    c.mirror(lambda s: c.line(CX + s * 2, g.top - 1, CX + s * (4 + g.big), max(g.top - 4 - g.big, 3), "D", "HEAD"))
    def arm(s):
        x0 = CX + s * nw / 2
        c.line(x0, g.top + g.bh * .55, x0 + s * 3, g.top + g.bh * .3, "S", "HEAD")
        c.line(x0 + s * 3, g.top + g.bh * .3, x0 + s * 2, g.top + g.bh * .75, "S", "HEAD")
    c.mirror(arm)
    if g.branch == "ENGINE":
        c.rect(CX - .5, g.top + g.bh * .45, 1, g.bh * .45, "M", "HEAD")


def atlas(c, g):
    tw = g.bw
    c.poly([(CX - tw / 2, g.top + g.bh * .35), (CX + tw / 2, g.top + g.bh * .35), (CX + tw * .3, g.top + g.bh), (CX - tw * .3, g.top + g.bh)], "B", "HEAD")
    c.ell(CX, g.top + g.bh * .25, tw * .22, g.bh * .25, "B", "HEAD")
    # arms raised to hold the sky
    c.mirror(lambda s: c.rect(CX + s * tw * .42 - 1, g.top - 2, 3, g.bh * .45, "B", "HEAD"))
    oy = g.top - 3 - g.bh * .2
    c.ell(CX, oy, tw * .3, g.bh * .2 + .5, "M" if g.branch else "W", "HEAD")
    c.ell(CX - tw * .08, oy - 1, tw * .08 + .4, g.bh * .05 + .5, "L", "HEAD")


SPECIES = [
    # id, rarity, builder, palette B,S,L,D,W,E, names, legs scale
    ("iron_cub", "COMMON", iron_cub, ("#7A808A", "#555B66", "#A3A9B3", "#3A3D44", "#D9D4C7", "#1A1A1A"),
     ["Iron Cub", "Iron Bruin", "Anvil Bruin", "Ore Strider", "Quicksilver Bruin", "Forgeback", "Mainline Ursa", "Mercury Ursa"], 1.0),
    ("chalk_sprite", "COMMON", chalk_sprite, ("#E4E0EC", "#B4ACC6", "#FFFFFF", "#9E96B4", "#FFFFFF", "#1A1A1A"),
     ["Chalk Mote", "Chalk Wisp", "Grip Wraith", "Dust Comet", "Powder Veil", "Magnesia Golem", "Chalkstorm", "White Aurora"], .5),
    ("rope_hare", "COMMON", rope_hare, ("#C9A27E", "#9C7656", "#E6C6A5", "#2E2E33", "#F3E6D6", "#1A1A1A"),
     ["Rope Kit", "Skip Hare", "Battle-Rope Hare", "Double-Under Hare", "Lasso Hare", "Thunderlash Hare", "Cadence Jackrabbit", "Ribbon Hare"], 1.0),
    ("roller_pup", "COMMON", roller_pup, ("#4F7CC2", "#375C94", "#79A2DE", "#263F66", "#E9EEF6", "#1A1A1A"),
     ["Roller Pup", "Foam Hound", "Ridgeback Roller", "Treadhound", "Unwind Spaniel", "Steamroller Mastiff", "Conveyor Greyhound", "Release Borzoi"], 1.0),
    ("plate_tortoise", "UNCOMMON", plate_tortoise, ("#7FA36B", "#5E7F4E", "#A3C48F", "#3A3A3A", "#6A6A6A", "#1A1A1A"),
     ["Plate Hatchling", "Plate Tortoise", "Stack Tortoise", "Marathon Shell", "Coil Terrapin", "Bumper Fortress", "Ultra Carapace", "Lotus Terrapin"], .7),
    ("box_frog", "UNCOMMON", box_frog, ("#6DAA4F", "#4F8436", "#93CC73", "#B5835A", "#F4F1E4", "#1A1A1A"),
     ["Box Froglet", "Box Frog", "Crate Bullfrog", "Hurdle Frog", "Splits Treefrog", "Platform Goliath", "Steeplechaser", "Canopy Leaper"], .7),
    ("sandbag_badger", "UNCOMMON", sandbag_badger, ("#B8A27A", "#8C7853", "#D6C39C", "#34302C", "#F4F1E4", "#F4F1E4"),
     ["Sack Kit", "Sandbag Badger", "Strongbag Badger", "Rucksack Badger", "Beanbag Badger", "Boulder Brock", "Ruck Marshal", "Hourglass Brock"], .9),
    ("kettle_ram", "RARE", kettle_ram, ("#3A3C42", "#24262B", "#5C5F68", "#24262B", "#E8E1D3", "#F4F1E4"),
     ["Kettle Lamb", "Kettle Ram", "Swing Ram", "Snatch Ram", "Halo Ram", "Cannonball Ram", "Long-Cycle Ram", "Windmill Ram"], 1.0),
    ("sled_ox", "RARE", sled_ox, ("#8A5A3C", "#66412A", "#AD7B58", "#3B2A20", "#E8DCC2", "#1A1A1A"),
     ["Sled Calf", "Sled Ox", "Prowler Ox", "Trail Yak", "Drift Ox", "Freight Aurochs", "Expedition Yak", "Glacier Ox"], 1.0),
    ("barbell_drake", "EPIC", barbell_drake, ("#3E6E5C", "#2B4F42", "#5E9480", "#B8BCC4", "#DCE8D9", "#1A1A1A"),
     ["Barbell Whelp", "Barbell Drake", "Deadlift Drake", "Thruster Drake", "Overhead Drake", "Plate Wyrm", "Wind Wyrm", "Arc Wyrm"], 1.0),
    ("metronome_mantis", "EPIC", metronome_mantis, ("#8DBF3F", "#6A9A2A", "#B5DD6E", "#3F5A1C", "#F4F1E4", "#1A1A1A"),
     ["Tempo Nymph", "Metronome Mantis", "Pause-Rep Mantis", "Interval Mantis", "Adagio Mantis", "Eccentric Mantis", "Allegro Mantis", "Largo Mantis"], 1.2),
    ("atlas", "LEGENDARY", atlas, ("#9A8F84", "#746A60", "#BDB3A8", "#4A433C", "#8FC6F2", "#1A1A1A"),
     ["Atlas Seed", "Young Atlas", "Pillar Atlas", "Wayfarer Atlas", "Meridian Atlas", "Atlas Who Bears", "Atlas Who Walks", "Atlas Who Turns"], 1.0),
]
NEW = {"rope_hare", "roller_pup", "box_frog", "sandbag_badger", "sled_ox", "metronome_mantis"}


class G: pass


def build(sp, stage, branch):
    sid, rarity, fn, pal, names, legk = sp
    bw, bh, lh, lw = DIMS[stage]
    if branch == "POWER": bw += 3; bh -= 1; lw += 1
    if branch == "ENGINE": bw -= 2; bh += 1; lh += 1
    if sid == "metronome_mantis": bw -= 2; bh += 2
    if sid == "atlas": bh -= 2
    if sid == "atlas" and stage in ("ADULT", "TITAN"): bh -= 2
    lh = max(1, round(lh * legk))
    g = G(); g.bw, g.bh, g.lh, g.lw, g.branch = bw, bh, lh, lw, branch
    g.big = STAGES.index(stage) / 3 * 2
    g.top = FOOT - lh + 1 - bh
    g.eye = g.top + bh * (.42 if sid not in ("box_frog",) else .1)
    if sid == "metronome_mantis": g.eye = g.top + bh * .18
    if sid == "atlas": g.eye = g.top + bh * .2
    if sid == "plate_tortoise": g.eye = g.top + bh * .62
    c = C()
    # legs
    lx = bw * .22 if sid != "metronome_mantis" else bw * .15
    c.rect(round(CX - lx - lw / 2), FOOT - lh + 1, lw, lh, "D", "LEG_L")
    c.rect(round(CX + lx - lw / 2), FOOT - lh + 1, lw, lh, "D", "LEG_R")
    fn(c, g)
    shade(c)
    # branch mark on the body, adult and titan only
    face = {}
    ey = round(g.eye)
    es = max(2, round(bw * (.2 if sid not in ("box_frog",) else .3)))
    if sid == "atlas": es = max(1, round(bw * .1))
    ew = 2 if stage != "HATCHLING" or sid in ("box_frog",) else 2
    for s in (-1, 1):
        x = round(CX + s * es - ew / 2)
        for dx in range(ew):
            for dy in range(2):
                c.put(x + dx, ey + dy, "W" if (dx == ew - 1 and dy == 0 and stage != "HATCHLING") else "E", "EYE")
        if branch == "POWER":
            c.put(x + (1 if s < 0 else 0), ey - 1, "K", "BROW"); c.put(x + (0 if s < 0 else 1), ey - 2, "K", "BROW")
    if sid not in ("iron_cub", "roller_pup", "sled_ox", "box_frog", "rope_hare"):
        c.rect(CX - 1, ey + 3, 2, 1, "K", "SMILE")
    if branch and stage in ("ADULT", "TITAN") and sid not in ("atlas",):
        if branch == "POWER":
            for s in (-1, 1):
                c.put(CX + s * (bw / 2 - 2), g.top + bh * .55, "M", "HEAD"); c.put(CX + s * (bw / 2 - 2), g.top + bh * .55 + 1, "M", "HEAD")
        if branch == "ENGINE":
            for s in (-1, 1):
                c.line(CX + s * (bw / 2 - 2), g.top + bh * .55, CX + s * (bw / 2 - 4), g.top + bh * .75, "M", "HEAD")
        if branch == "FLOW":
            c.put(CX - .5, g.top + bh * .78, "M", "HEAD"); c.put(CX + .5, g.top + bh * .78, "M", "HEAD")
    # feet in the species' dark detail; titan gets mark-coloured toes
    if stage == "TITAN":
        for part in ("LEG_L", "LEG_R"):
            xs = [x for (x, y), (i, p) in c.p.items() if p == part and y == FOOT]
            for x in xs: c.p[(x, FOOT)][0] = "M"
    outline(c)
    # run-length rows per part
    parts = {}
    for (x, y), (ink, pt) in sorted(c.p.items(), key=lambda kv: (kv[0][1], kv[0][0])):
        rows = parts.setdefault(pt, [])
        if rows and rows[-1][1] == y and rows[-1][0] + rows[-1][2] == x and rows[-1][3] == ink:
            rows[-1][2] += 1
        else:
            rows.append([x, y, 1, ink])
    xs = [k[0] for k in c.p]; ys = [k[1] for k in c.p]
    bbox = [min(xs), min(ys), max(xs), max(ys)]
    head_top = min(y for (x, y), (i, p) in c.p.items() if p == "HEAD")
    idx = {"HATCHLING": 0, "JUVENILE": 1}[stage] if branch is None else (2 if stage == "ADULT" else 5) + BRANCHES.index(branch)
    B, S, L, D, W, E = pal
    return {
        "species": sid, "rarity": rarity, "stage": stage, "branch": branch,
        "key": f"{sid}.{stage.lower()}" + (f".{branch.lower()}" if branch else ""),
        "name": names[idx],
        "palette": {"K": "#1A1A1A", "B": B, "S": S, "L": L, "D": D, "W": W, "E": E, "M": MARK[branch]},
        "parts": parts,
        "anchors": {"bbox": bbox, "headTop": head_top, "eyeY": ey, "gearDy": head_top - 15, "faceDy": ey - 22,
                    "swimLift": max(0, ey - 23), "shadowW": max(6, bbox[2] - bbox[0] + 1 - 8)},
        "pixels": len(c.p),
    }


def forms():
    out = []
    for sp in SPECIES:
        for st in STAGES:
            for br in ([None] if st in ("HATCHLING", "JUVENILE") else BRANCHES):
                out.append(build(sp, st, br))
    return out


def hexrgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def png(path, W, H, px):
    raw = b"".join(b"\x00" + bytes(px[y * W * 3:(y + 1) * W * 3]) for y in range(H))
    def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xffffffff)
    open(path, "wb").write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", W, H, 8, 2, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


if __name__ == "__main__":
    fs = forms()
    json.dump(fs, open(sys.argv[1] + "/forms.json", "w"))
    # QA sheet: rows = species, cols = 8 forms, each cell 44x36 crop (x10..54, y2..38), scale 3
    cw, ch, sc = 44, 38, 3
    W, H = cw * 8 * sc, ch * 12 * sc
    buf = bytearray([250, 250, 247] * W * H)
    for i, f in enumerate(fs):
        r, col = divmod(i, 8)
        for pt, rows in f["parts"].items():
            for x, y, w, ink in rows:
                rgb = hexrgb(f["palette"][ink])
                for xx in range(x, x + w):
                    cx_, cy_ = xx - 10, y - 0
                    if 0 <= cx_ < cw and 0 <= cy_ < ch:
                        for a in range(sc):
                            for b in range(sc):
                                p = ((r * ch + cy_) * sc + a) * W + (col * cw + cx_) * sc + b
                                buf[p * 3:p * 3 + 3] = bytes(rgb)
        for xx in range(cw * sc):  # ground line
            p = ((r * ch + 35) * sc + 0) * W + col * cw * sc + xx
            if buf[p * 3:p * 3 + 3] == bytes([250, 250, 247]): buf[p * 3:p * 3 + 3] = bytes([200, 200, 200])
    png(sys.argv[1] + "/sheet.png", W, H, buf)
    for f in fs:
        b = f["anchors"]["bbox"]
        warn = []
        if b[0] < 15 or b[2] > 48: warn.append("x-out")
        if b[1] < 2: warn.append("y-out")
        if warn: print(f["key"], b, warn)
    print(len(fs), "forms")
