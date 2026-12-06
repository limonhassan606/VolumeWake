#!/usr/bin/env python3
"""
Generates the VolumeWake logo assets from a single piece of geometry so the Android vector
drawables and the Play Store PNG can never drift apart.

Concept: a rounded power symbol (ring with a gap + stem) that radiates two sound waves - the
"volume up" cue - on a deep-blue -> violet gradient.

Outputs (relative to the repository root):
  app/src/main/res/drawable/ic_launcher_background.xml   adaptive icon background (gradient)
  app/src/main/res/drawable/ic_launcher_foreground.xml   adaptive icon foreground (white glyph)
  app/src/main/res/drawable/ic_launcher_monochrome.xml   themed icon (Android 13+)
  app/src/main/res/drawable/ic_stat_power.xml             notification / quick-settings glyph
  app/src/main/res/drawable/ic_shortcut_power.xml         launcher shortcut icon
  store/play_store_icon_512.png                           Play Store icon, 512x512
  store/logo_preview.png                                  adaptive-icon preview on a launcher mask

Usage: python3 tools/generate_icon.py      (needs Pillow for the PNGs)
"""
import math
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res", "drawable")

# ---- geometry in the 108 x 108 adaptive-icon viewport (safe zone = central 66 x 66) ----------
CX, CY = 46.0, 56.0          # centre of the power ring
RING_R, RING_W = 19.0, 6.0   # ring radius / stroke
GAP_DEG = 38.0               # half-width of the gap at 12 o'clock
STEM = (46.0, 33.0, 46.0, 52.0)
STEM_W = 6.0
WAVES = [(29.0, 4.5, 1.0), (37.0, 4.5, 0.7)]  # (radius, stroke, alpha)
WAVE_DEG = 35.0              # waves span +-35 degrees around 3 o'clock

# ---- palette ------------------------------------------------------------------------------
BLUE = "#1E3A8A"
MID = "#4B3FC7"
VIOLET = "#7C3AED"
WHITE = "#FFFFFF"


def pt(r, deg_from_east):
    a = math.radians(deg_from_east)
    return CX + r * math.cos(a), CY + r * math.sin(a)


def f(v):
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return s if s != "-0" else "0"


def ring_path():
    # start on the right of the gap, sweep clockwise the long way round to the left of the gap
    a0 = -90 + GAP_DEG
    a1 = -90 - GAP_DEG
    x0, y0 = pt(RING_R, a0)
    x1, y1 = pt(RING_R, a1)
    return f"M{f(x0)},{f(y0)} A{f(RING_R)},{f(RING_R)} 0 1 1 {f(x1)},{f(y1)}"


def wave_path(r):
    x0, y0 = pt(r, -WAVE_DEG)
    x1, y1 = pt(r, WAVE_DEG)
    return f"M{f(x0)},{f(y0)} A{f(r)},{f(r)} 0 0 1 {f(x1)},{f(y1)}"


def stem_path():
    return f"M{f(STEM[0])},{f(STEM[1])} L{f(STEM[2])},{f(STEM[3])}"


def glyph_paths(color, indent="    ", with_alpha=True):
    out = []

    def stroke(path, width, alpha=1.0):
        a = f' android:strokeAlpha="{f(alpha)}"' if (with_alpha and alpha < 1.0) else ""
        out.append(
            f'{indent}<path\n{indent}    android:pathData="{path}"\n'
            f'{indent}    android:strokeColor="{color}"\n'
            f'{indent}    android:strokeWidth="{f(width)}"\n'
            f'{indent}    android:strokeLineCap="round"{a}/>'
        )

    stroke(ring_path(), RING_W)
    stroke(stem_path(), STEM_W)
    for r, w, alpha in WAVES:
        stroke(wave_path(r), w, alpha)
    return "\n".join(out)


def write(name, text):
    os.makedirs(RES, exist_ok=True)
    with open(os.path.join(RES, name), "w") as fh:
        fh.write(text)
    print("wrote", name)


def vector(width_dp, vp, body, extra_ns=""):
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        f'<vector xmlns:android="http://schemas.android.com/apk/res/android"{extra_ns}\n'
        f'    android:width="{width_dp}dp"\n    android:height="{width_dp}dp"\n'
        f'    android:viewportWidth="{vp}"\n    android:viewportHeight="{vp}">\n'
        f"{body}\n</vector>\n"
    )


def build_xml():
    # Background: diagonal gradient + soft highlight in the upper-left corner.
    bg = f"""    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="8" android:startY="0"
                android:endX="100" android:endY="108">
                <item android:offset="0" android:color="{BLUE}"/>
                <item android:offset="0.55" android:color="{MID}"/>
                <item android:offset="1" android:color="{VIOLET}"/>
            </gradient>
        </aapt:attr>
    </path>
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="radial"
                android:centerX="30" android:centerY="22"
                android:gradientRadius="80">
                <item android:offset="0" android:color="#33FFFFFF"/>
                <item android:offset="1" android:color="#00FFFFFF"/>
            </gradient>
        </aapt:attr>
    </path>"""
    write("ic_launcher_background.xml",
          vector(108, 108, bg, '\n    xmlns:aapt="http://schemas.android.com/aapt"'))

    write("ic_launcher_foreground.xml", vector(108, 108, glyph_paths(WHITE)))
    write("ic_launcher_monochrome.xml", vector(108, 108, glyph_paths("#FF000000", with_alpha=False)))

    # Notification / tile glyph: crop the 108 viewport to the glyph's bounding box.
    body = '    <group android:translateX="-22" android:translateY="-22">\n' + \
           glyph_paths(WHITE, indent="        ", with_alpha=False) + "\n    </group>"
    write("ic_stat_power.xml", vector(24, 64, body))

    # Shortcut icon: glyph on a brand-coloured disc.
    body = (
        f'    <path android:fillColor="{MID}" android:pathData="M54,54m-52,0a52,52 0 1,1 104,0a52,52 0 1,1 -104,0"/>\n'
        + glyph_paths(WHITE)
    )
    write("ic_shortcut_power.xml", vector(48, 108, body))


# ---- PNG rendering (Pillow) ---------------------------------------------------------------
def hex_rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def lerp(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


def render_png(size=512, ss=4):
    from PIL import Image, ImageDraw, ImageFilter

    n = size * ss
    k = n / 108.0

    # diagonal gradient with the same three stops as the vector
    stops = [(0.0, hex_rgb(BLUE)), (0.55, hex_rgb(MID)), (1.0, hex_rgb(VIOLET))]
    gx0, gy0, gx1, gy1 = 8, 0, 100, 108
    dx, dy = gx1 - gx0, gy1 - gy0
    denom = dx * dx + dy * dy
    base = Image.new("RGB", (n, n))
    px = base.load()
    for y in range(n):
        vy = y / k
        for x in range(n):
            vx = x / k
            t = ((vx - gx0) * dx + (vy - gy0) * dy) / denom
            t = max(0.0, min(1.0, t))
            for i in range(len(stops) - 1):
                if stops[i][0] <= t <= stops[i + 1][0]:
                    u = (t - stops[i][0]) / (stops[i + 1][0] - stops[i][0])
                    px[x, y] = tuple(int(c) for c in lerp(stops[i][1], stops[i + 1][1], u))
                    break

    # soft highlight (radial, centre (30,22), radius 80, alpha 0.2 -> 0)
    hl = Image.new("L", (n, n), 0)
    hp = hl.load()
    for y in range(0, n):
        for x in range(0, n):
            d = math.hypot(x / k - 30, y / k - 22) / 80.0
            if d < 1:
                hp[x, y] = int(255 * 0.2 * (1 - d))
    base = Image.composite(Image.new("RGB", (n, n), (255, 255, 255)), base, hl)

    # glyph on its own layer so wave alpha works
    layer = Image.new("RGBA", (n, n), (0, 0, 0, 0))

    def stroke_arc(r, w, a0, a1, alpha=1.0):
        d = Image.new("RGBA", (n, n), (0, 0, 0, 0))
        dd = ImageDraw.Draw(d)
        outer = r + w / 2
        bbox = [(CX - outer) * k, (CY - outer) * k, (CX + outer) * k, (CY + outer) * k]
        col = (255, 255, 255, int(255 * alpha))
        # PIL measures clockwise from 3 o'clock, like screen coordinates.
        a0, a1 = a0 % 360, a1 % 360
        if a0 <= a1:
            dd.arc(bbox, a0, a1, fill=col, width=int(w * k))
        else:
            dd.arc(bbox, a0, 360, fill=col, width=int(w * k))
            dd.arc(bbox, 0, a1, fill=col, width=int(w * k))
        for ang in (a0, a1):
            ex = CX + r * math.cos(math.radians(ang))
            ey = CY + r * math.sin(math.radians(ang))
            rad = w / 2 * k
            dd.ellipse([ex * k - rad, ey * k - rad, ex * k + rad, ey * k + rad], fill=col)
        layer.alpha_composite(d)

    stroke_arc(RING_R, RING_W, -90 + GAP_DEG, -90 - GAP_DEG)
    # stem
    d = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    dd = ImageDraw.Draw(d)
    dd.line([STEM[0] * k, STEM[1] * k, STEM[2] * k, STEM[3] * k], fill=(255, 255, 255, 255), width=int(STEM_W * k))
    rad = STEM_W / 2 * k
    for ex, ey in ((STEM[0], STEM[1]), (STEM[2], STEM[3])):
        dd.ellipse([ex * k - rad, ey * k - rad, ex * k + rad, ey * k + rad], fill=(255, 255, 255, 255))
    layer.alpha_composite(d)
    for r, w, alpha in WAVES:
        stroke_arc(r, w, -WAVE_DEG, WAVE_DEG, alpha)

    # soft drop shadow under the glyph for depth
    shadow = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    sa = layer.split()[3].point(lambda v: int(v * 0.30))
    shadow.putalpha(sa)
    shadow = shadow.filter(ImageFilter.GaussianBlur(1.6 * k))
    shifted = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    shifted.paste(shadow, (0, int(1.4 * k)))

    img = base.convert("RGBA")
    img.alpha_composite(shifted)
    img.alpha_composite(layer)
    return img.resize((size, size), Image.LANCZOS)


def main():
    build_xml()
    try:
        from PIL import Image, ImageDraw
    except ImportError:
        print("Pillow missing - skipped PNG output")
        return
    os.makedirs(os.path.join(ROOT, "store"), exist_ok=True)
    icon = render_png(512)
    icon.convert("RGB").save(os.path.join(ROOT, "store", "play_store_icon_512.png"), optimize=True)
    print("wrote store/play_store_icon_512.png")

    # preview: how a launcher would mask it (circle + squircle-ish rounded square)
    prev = Image.new("RGB", (1100, 360), (245, 246, 252))
    for i, (shape, x) in enumerate((("circle", 30), ("round", 390), ("square", 750))):
        im = icon.resize((300, 300), Image.LANCZOS)
        mask = Image.new("L", (300, 300), 0)
        md = ImageDraw.Draw(mask)
        if shape == "circle":
            md.ellipse([0, 0, 299, 299], fill=255)
        elif shape == "round":
            md.rounded_rectangle([0, 0, 299, 299], radius=84, fill=255)
        else:
            md.rounded_rectangle([0, 0, 299, 299], radius=20, fill=255)
        prev.paste(im.convert("RGB"), (x, 30), mask)
    prev.save(os.path.join(ROOT, "store", "logo_preview.png"), optimize=True)
    print("wrote store/logo_preview.png")


if __name__ == "__main__":
    main()
