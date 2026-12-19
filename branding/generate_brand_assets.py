"""Generate Tela's brand assets, launcher PNG fallbacks, preview GIF and storyboard.

The Tela mark is drawn from one shared geometry definition (108 x 108 viewBox):
a white speech bubble, a deep-indigo threaded 't', and a saffron signal dot.
Run from the repository root:  python branding/generate_brand_assets.py
"""
from __future__ import annotations

import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
BRAND = ROOT / "branding"
RES = ROOT / "app" / "src" / "main" / "res"

# Brand palette
NAVY = (9, 15, 46)
NAVY_2 = (16, 26, 78)
INDIGO = (41, 46, 166)
VIOLET = (74, 54, 184)
TEAL = (16, 148, 142)
TEAL_BRIGHT = (47, 227, 200)
BLUE = (61, 123, 255)
SAFFRON = (255, 154, 61)
WHITE = (255, 255, 255)
LETTER = (15, 22, 70)
MUTED = (170, 181, 219)

FONT_BOLD = r"C:\Windows\Fonts\segoeuib.ttf"
FONT_SEMI = r"C:\Windows\Fonts\seguisb.ttf"
FONT_REG = r"C:\Windows\Fonts\segoeui.ttf"
FONT_LIGHT = r"C:\Windows\Fonts\segoeuil.ttf"

SS = 3  # supersampling for the 108-unit mark geometry


def font(path: str, size: int) -> ImageFont.FreeTypeFont:
    try:
        return ImageFont.truetype(path, size)
    except OSError:
        return ImageFont.load_default()


def ease_out_cubic(t: float) -> float:
    t = max(0.0, min(1.0, t))
    return 1 - (1 - t) ** 3


def ease_out_back(t: float, overshoot: float = 1.70158) -> float:
    t = max(0.0, min(1.0, t))
    c3 = overshoot + 1
    return 1 + c3 * (t - 1) ** 3 + overshoot * (t - 1) ** 2


def ease_in_out(t: float) -> float:
    t = max(0.0, min(1.0, t))
    return 3 * t * t - 2 * t * t * t


def progress(t: float, start: float, end: float) -> float:
    if t <= start:
        return 0.0
    if t >= end:
        return 1.0
    return (t - start) / (end - start)


def linear_gradient(size: tuple[int, int], stops: list[tuple[float, tuple[int, int, int]]],
                    start: tuple[float, float] = (0.0, 0.0),
                    end: tuple[float, float] = (1.0, 1.0)) -> Image.Image:
    """Diagonal multi-stop linear gradient, returned as RGB image."""
    w, h = size
    ys, xs = np.mgrid[0:h, 0:w].astype(np.float32)
    dx, dy = end[0] - start[0], end[1] - start[1]
    denom = dx * dx + dy * dy
    t = np.clip(((xs / max(w - 1, 1) - start[0]) * dx + (ys / max(h - 1, 1) - start[1]) * dy) / denom, 0, 1)
    positions = [s[0] for s in stops]
    colors = np.array([s[1] for s in stops], dtype=np.float32)
    out = np.zeros((h, w, 3), dtype=np.float32)
    for c in range(3):
        out[..., c] = np.interp(t, positions, colors[:, c])
    return Image.fromarray(out.astype(np.uint8), "RGB")


def bubble_tail_points(n: int = 32) -> list[tuple[float, float]]:
    """Closed curved tail attached to the bubble's lower-left edge."""
    # Two chained cubic curves: tail tip at (34, 82), sweeping back up to (53, 67).
    p0, p1, p2, p3 = (40.0, 65.0), (39.5, 71.0), (37.5, 77.0), (34.0, 82.0)
    q0, q1, q2, q3 = (34.0, 82.0), (40.5, 79.5), (48.0, 74.5), (53.0, 67.0)
    pts: list[tuple[float, float]] = []
    for i in range(n + 1):
        t = i / n
        mt = 1 - t
        x = mt**3 * p0[0] + 3 * mt * mt * t * p1[0] + 3 * mt * t * t * p2[0] + t**3 * p3[0]
        y = mt**3 * p0[1] + 3 * mt * mt * t * p1[1] + 3 * mt * t * t * p2[1] + t**3 * p3[1]
        pts.append((x, y))
    for i in range(1, n + 1):
        t = i / n
        mt = 1 - t
        x = mt**3 * q0[0] + 3 * mt * mt * t * q1[0] + 3 * mt * t * t * q2[0] + t**3 * q3[0]
        y = mt**3 * q0[1] + 3 * mt * mt * t * q1[1] + 3 * mt * t * t * q2[1] + t**3 * q3[1]
        pts.append((x, y))
    return pts


def stem_points(n: int = 48) -> list[tuple[float, float]]:
    """The t's vertical stroke with a soft curved foot."""
    p0, p1, p2, p3 = (54.0, 40.5), (54.0, 58.0), (54.0, 63.0), (57.8, 65.0)
    pts = [(p0[0], p0[1] + (p1[1] - p0[1]) * i / n) for i in range(n + 1)]
    for i in range(1, n + 1):
        t = i / n
        mt = 1 - t
        x = mt**3 * p1[0] + 3 * mt * mt * t * p2[0] + 3 * mt * t * t * (p2[0] + 2.5) + t**3 * (64.2)
        y = mt**3 * p1[1] + 3 * mt * mt * t * p2[1] + 3 * mt * t * t * 63.4 + t**3 * 62.4
        pts.append((x, y))
    return pts


STEM = stem_points()
CROSSBAR = [(44.5, 47.5), (64.5, 47.5)]


def trim_polyline(points: list[tuple[float, float]], fraction: float) -> list[tuple[float, float]]:
    if fraction <= 0:
        return []
    if fraction >= 1:
        return points
    lengths = [0.0]
    for a, b in zip(points, points[1:]):
        lengths.append(lengths[-1] + math.dist(a, b))
    target = lengths[-1] * fraction
    out = [points[0]]
    for i in range(1, len(points)):
        if lengths[i] <= target:
            out.append(points[i])
        else:
            span = lengths[i] - lengths[i - 1]
            if span > 0:
                f = (target - lengths[i - 1]) / span
                out.append((points[i - 1][0] + (points[i][0] - points[i - 1][0]) * f,
                            points[i - 1][1] + (points[i][1] - points[i - 1][1]) * f))
            break
    return out


def draw_round_polyline(draw: ImageDraw.ImageDraw, pts: list[tuple[float, float]], width: float,
                        fill: tuple[int, ...], scale: float, origin: tuple[float, float] = (0, 0)) -> None:
    if len(pts) < 2:
        if len(pts) == 1:
            x, y = pts[0]
            r = width / 2
            draw.ellipse([(origin[0] + x * scale - r, origin[1] + y * scale - r),
                          (origin[0] + x * scale + r, origin[1] + y * scale + r)], fill=fill)
        return
    scaled = [(origin[0] + x * scale, origin[1] + y * scale) for x, y in pts]
    r = width * scale / 2
    draw.line(scaled, fill=fill, width=max(1, int(round(width * scale))), joint="curve")
    for px, py in scaled:
        draw.ellipse([px - r, py - r, px + r, py + r], fill=fill)


def draw_mark(layer_size: int, t: float = 10.0, alpha: float = 1.0, scale: float = 1.0,
              glow: bool = False) -> Image.Image:
    """Render only the Tela mark (no tile background) at layer_size pixels.

    t drives the animation timeline in seconds (use 10.0 for the fully drawn mark).
    scale/alpha apply to the whole mark; mark is centered in the square layer.
    Returns RGBA image.
    """
    # Render at supersampled resolution then downsample for smooth edges.
    work = layer_size * SS
    img = Image.new("RGBA", (work, work), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img, "RGBA")
    unit = work / 108.0
    # All mark geometry lives in a centered 108-unit square.
    origin = (0.0, 0.0)

    # Animation entrances
    mark_p = ease_out_cubic(progress(t, 0.10, 0.50))
    stem_p = ease_in_out(progress(t, 0.32, 0.70))
    cross_p = ease_in_out(progress(t, 0.58, 0.88))
    dot_p = ease_out_back(progress(t, 0.72, 1.02))
    appear = mark_p * alpha
    if appear <= 0:
        return img.resize((layer_size, layer_size), Image.LANCZOS)

    # Overall scale + entrance scale, centered around 54,54
    s = scale * (0.82 + 0.18 * mark_p) * unit
    cx, cy = work / 2, work / 2
    def tx(pt: tuple[float, float]) -> tuple[float, float]:
        return (cx + (pt[0] - 54.0) * s, cy + (pt[1] - 54.0) * s)

    # Soft glow behind the bubble (optional, for hero art)
    if glow:
        glow_layer = Image.new("RGBA", (work, work), (0, 0, 0, 0))
        gd = ImageDraw.Draw(glow_layer)
        x0, y0 = tx((28, 33)); x1, y1 = tx((78, 68))
        gd.rounded_rectangle([x0, y0, x1, y1], radius=13 * s, fill=(47, 227, 200, int(105 * appear)))
        glow_layer = glow_layer.filter(ImageFilter.GaussianBlur(radius=work * 0.055))
        img.alpha_composite(glow_layer)
        draw = ImageDraw.Draw(img, "RGBA")

    # Bubble body
    bubble_alpha = int(255 * appear)
    x0, y0 = tx((28, 33)); x1, y1 = tx((78, 68))
    draw.rounded_rectangle([x0, y0, x1, y1], radius=13 * s, fill=(*WHITE, bubble_alpha))

    # Tail: draw only once the bubble entrance has started; grows with mark_p.
    tail_pts = bubble_tail_points()
    # Reveal tail along its closing edge after body pops in (from 0.15 to 0.55)
    tail_p = ease_out_cubic(progress(t, 0.14, 0.56)) if t < 5 else 1.0
    if tail_p > 0:
        drawn_tail = tail_pts[: max(2, int(len(tail_pts) * (0.35 + 0.65 * tail_p)))]
        poly = [tx(p) for p in drawn_tail]
        # close back to the bubble edge so the tail reads as solid shape
        poly.append(tx((40.0, 67.0)))
        draw.polygon(poly, fill=(*WHITE, bubble_alpha))

    # Threaded 't'
    letter_alpha = int(255 * appear)
    if stem_p > 0:
        draw_round_polyline(draw, trim_polyline(STEM, stem_p), 5.6, (*LETTER, letter_alpha), s,
                            origin=(cx - 54.0 * s, cy - 54.0 * s))
    if cross_p > 0:
        draw_round_polyline(draw, trim_polyline(CROSSBAR, cross_p), 5.6, (*LETTER, letter_alpha), s,
                            origin=(cx - 54.0 * s, cy - 54.0 * s))

    # Saffron signal dot
    if dot_p > 0 and t < 5:
        r = 5.2 * s * dot_p
        dx, dy = tx((76.0, 26.5))
        draw.ellipse([dx - r, dy - r, dx + r, dy + r], fill=(*SAFFRON, int(255 * min(1.0, appear * 1.2))))

    # Shimmer sweep across the bubble shortly after it lands
    shim_p = ease_in_out(progress(t, 0.86, 1.22))
    if 0 < shim_p < 1:
        shim = Image.new("RGBA", (work, work), (0, 0, 0, 0))
        sd = ImageDraw.Draw(shim)
        band_x = (18 + 78 * shim_p) * s + (cx - 54.0 * s)
        band = [(band_x - 7 * s, (30) * s + (cy - 54.0 * s)), (band_x + 3 * s, (30) * s + (cy - 54.0 * s)),
                (band_x - 19 * s, (71) * s + (cy - 54.0 * s)), (band_x - 29 * s, (71) * s + (cy - 54.0 * s))]
        sd.polygon(band, fill=(255, 255, 255, 70))
        # Mask with the bubble body + tail silhouette
        mask = Image.new("L", (work, work), 0)
        md = ImageDraw.Draw(mask)
        md.rounded_rectangle([x0, y0, x1, y1], radius=13 * s, fill=255)
        mask = mask.filter(ImageFilter.GaussianBlur(radius=work * 0.002))
        shim.putalpha(Image.composite(shim.getchannel("A"), Image.new("L", (work, work), 0), mask))
        img.alpha_composite(shim)

    return img.resize((layer_size, layer_size), Image.LANCZOS)


def icon_tile(size: int, ss: int = 2) -> Image.Image:
    """Full app icon: gradient tile + Tela mark."""
    w = size * ss
    bg = linear_gradient((w, w), [(0.0, INDIGO), (0.48, (21, 27, 100)), (1.0, (11, 108, 122))],
                         start=(0.05, 0.0), end=(0.95, 1.0)).convert("RGBA")
    # Soft radial teal glow bottom-right, violet glow top-left
    glow = Image.new("RGBA", (w, w), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([w * 0.58, w * 0.55, w * 1.25, w * 1.22], fill=(47, 227, 200, 70))
    gd.ellipse([-w * 0.25, -w * 0.30, w * 0.5, w * 0.45], fill=(116, 92, 255, 70))
    glow = glow.filter(ImageFilter.GaussianBlur(radius=w * 0.14))
    bg.alpha_composite(glow)

    mark = draw_mark(w, t=1.8, scale=1.0)
    # Mark on the icon is a touch larger than the raw 108-unit art for stronger shelf presence.
    bg.alpha_composite(mark)

    # Rounded-square mask (Android adaptive masks handle this on device; legacy PNG uses this).
    mask = Image.new("L", (w, w), 0)
    md = ImageDraw.Draw(mask)
    md.rounded_rectangle([0, 0, w - 1, w - 1], radius=int(w * 0.225), fill=255)
    bg.putalpha(mask)
    return bg.resize((size, size), Image.LANCZOS)


def save_icon_pngs() -> None:
    icon_1024 = icon_tile(1024)
    icon_1024.save(BRAND / "tela-icon-1024.png")
    icon_tile(512).save(BRAND / "tela-icon-512.png")
    icon_tile(192).save(BRAND / "tela-icon-192.png")
    sizes = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for density, px in sizes.items():
        folder = RES / f"mipmap-{density}"
        folder.mkdir(parents=True, exist_ok=True)
        icon_tile(px, ss=4).save(folder / "ic_launcher.png")
        round_icon = icon_tile(px, ss=4)
        # Round fallback: place the rounded tile inside a circular mask.
        mask = Image.new("L", (px, px), 0)
        ImageDraw.Draw(mask).ellipse([0, 0, px - 1, px - 1], fill=255)
        round_icon.putalpha(mask)
        round_icon.save(folder / "ic_launcher_round.png")


def save_svg_sources() -> None:
    tail = "M 40 65 C 39.5 71 37.5 77 34 82 C 40.5 79.5 48 74.5 53 67 Z"
    svg = f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" role="img" aria-label="Tela app icon">
  <defs>
    <linearGradient id="telaBg" x1="4" y1="2" x2="104" y2="106" gradientUnits="userSpaceOnUse">
      <stop offset="0" stop-color="#292EA6"/>
      <stop offset="0.48" stop-color="#151B64"/>
      <stop offset="1" stop-color="#0B6C7A"/>
    </linearGradient>
    <clipPath id="telaTile"><rect width="108" height="108" rx="24"/></clipPath>
  </defs>
  <g clip-path="url(#telaTile)">
    <rect width="108" height="108" fill="url(#telaBg)"/>
    <circle cx="89" cy="93" r="35" fill="#2FE3C8" opacity="0.20"/>
    <circle cx="10" cy="8" r="32" fill="#745CFF" opacity="0.24"/>
    <rect x="28" y="33" width="50" height="35" rx="13" fill="#FFFFFF"/>
    <path d="{tail}" fill="#FFFFFF"/>
    <path d="M 54 40.5 L 54 58 C 54 63 57.8 65 64.2 62.4" fill="none" stroke="#0F1646" stroke-width="5.6" stroke-linecap="round" stroke-linejoin="round"/>
    <path d="M 44.5 47.5 L 64.5 47.5" fill="none" stroke="#0F1646" stroke-width="5.6" stroke-linecap="round"/>
    <circle cx="76" cy="26.5" r="5.2" fill="#FF9A3D"/>
  </g>
</svg>
'''
    (BRAND / "tela-logo.svg").write_text(svg, encoding="utf-8")

    mark_svg = '''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" role="img" aria-label="Tela mark">
  <rect x="28" y="33" width="50" height="35" rx="13" fill="#FFFFFF"/>
  <path d="M 40 65 C 39.5 71 37.5 77 34 82 C 40.5 79.5 48 74.5 53 67 Z" fill="#FFFFFF"/>
  <path d="M 54 40.5 L 54 58 C 54 63 57.8 65 64.2 62.4" fill="none" stroke="#0F1646" stroke-width="5.6" stroke-linecap="round"/>
  <path d="M 44.5 47.5 L 64.5 47.5" fill="none" stroke="#0F1646" stroke-width="5.6" stroke-linecap="round"/>
  <circle cx="76" cy="26.5" r="5.2" fill="#FF9A3D"/>
</svg>
'''
    (BRAND / "tela-mark.svg").write_text(mark_svg, encoding="utf-8")


def render_launch_frame(size: int, t: float, with_text: bool = True, for_gif: bool = True) -> Image.Image:
    """Dark launch-screen frame matching the Compose TelaLaunchScreen."""
    w, h = (size, size) if for_gif else (size, int(size * 1.35))
    ss = 2 if for_gif else 2
    W, H = w * ss, h * ss
    bg = linear_gradient((W, H), [(0.0, (6, 10, 34)), (0.52, NAVY_2), (1.0, (8, 55, 78))],
                         start=(0.1, 0.0), end=(0.9, 1.0)).convert("RGBA")
    glows = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glows)
    gd.ellipse([W * 0.58, -H * 0.12, W * 1.25, H * 0.55], fill=(47, 227, 200, 58))
    gd.ellipse([-W * 0.35, H * 0.55, W * 0.45, H * 1.25], fill=(95, 76, 255, 62))
    glows = glows.filter(ImageFilter.GaussianBlur(radius=W * 0.16))
    bg.alpha_composite(glows)

    mark_size = int(W * (0.40 if not for_gif else 0.44))
    mark = draw_mark(mark_size, t=t, glow=False)
    mx = (W - mark_size) // 2
    my = int(H * (0.36 if not for_gif else 0.30)) - mark_size // 2
    if for_gif:
        my = int(H * 0.43) - mark_size // 2
    bg.alpha_composite(mark, (mx, my))

    draw = ImageDraw.Draw(bg, "RGBA")
    if with_text:
        word_p = ease_out_cubic(progress(t, 0.82, 1.18))
        tag_p = ease_out_cubic(progress(t, 1.05, 1.45))
        # Wordmark
        f_word = font(FONT_BOLD, int(W * 0.185))
        word = "tela"
        bbox = draw.textbbox((0, 0), word, font=f_word)
        tw, th = bbox[2] - bbox[0], bbox[3] - bbox[1]
        wy = int(H * 0.59 if not for_gif else H * 0.63) + int((1 - word_p) * H * 0.025)
        draw.text(((W - tw) / 2 - bbox[0], wy), word, font=f_word, fill=(255, 255, 255, int(255 * word_p)))
        # Tagline
        f_tag = font(FONT_SEMI, int(W * 0.036))
        tag = "Private texting, made for India."
        tb = draw.textbbox((0, 0), tag, font=f_tag)
        tww = tb[2] - tb[0]
        draw.text(((W - tww) / 2, int(wy + th + H * 0.075)), tag, font=f_tag,
                  fill=(*MUTED, int(255 * tag_p)))
        # Bottom microcopy
        f_small = font(FONT_REG, int(W * 0.026))
        small = "ON-DEVICE SHIELD  •  MADE FOR INDIA"
        sb = draw.textbbox((0, 0), small, font=f_small)
        sw = sb[2] - sb[0]
        draw.text(((W - sw) / 2, H - int(H * 0.085)), small, font=f_small, fill=(142, 156, 203, 210))

    # Fade-out tail for the GIF loop / launch transition
    fade = 1 - ease_in_out(progress(t, 2.25, 2.6))
    frame = bg.resize((w, h), Image.LANCZOS)
    if fade < 1:
        overlay = Image.new("RGBA", (w, h), (6, 10, 34, int(255 * (1 - fade))))
        frame = Image.alpha_composite(frame.convert("RGBA"), overlay)
    return frame.convert("RGB")


def save_gif_and_storyboard() -> None:
    fps = 20
    duration = 2.6
    frames = []
    for i in range(int(duration * fps)):
        t = i / fps
        frames.append(render_launch_frame(420, t, with_text=True, for_gif=True))
    frames[0].save(BRAND / "tela-launch-animation.gif", save_all=True, append_images=frames[1:],
                   duration=int(1000 / fps), loop=0, optimize=True)

    times = [(0.22, "01  Thread appears"), (0.54, "02  Bubble resolves"),
             (0.84, "03  Identity draws"), (1.14, "04  Signal lands"),
             (1.65, "05  Brand settles")]
    frame_w, frame_h = 320, 400
    for idx, (t, label) in enumerate(times, 1):
        render_launch_frame(frame_w, t, with_text=True, for_gif=False).save(BRAND / f"intro-frame-{idx}.png")
    return times, frame_w, frame_h


def brand_sheet(times: list[tuple[float, str]]) -> None:
    W, H = 1920, 1320
    bg = linear_gradient((W, H), [(0.0, (7, 11, 34)), (0.55, (13, 21, 62)), (1.0, (8, 38, 64))],
                         start=(0.0, 0.0), end=(1.0, 1.0))
    glows = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glows)
    gd.ellipse([W * 0.60, -H * 0.3, W * 1.15, H * 0.5], fill=(47, 227, 200, 46))
    gd.ellipse([-W * 0.2, H * 0.5, W * 0.35, H * 1.25], fill=(95, 76, 255, 46))
    glows = glows.filter(ImageFilter.GaussianBlur(radius=170))
    bg = Image.alpha_composite(bg.convert("RGBA"), glows)
    draw = ImageDraw.Draw(bg, "RGBA")

    # Header
    draw.text((96, 64), "TELA  /  BRAND & MOTION SYSTEM", font=font(FONT_SEMI, 22), fill=(*TEAL_BRIGHT, 255))
    draw.text((92, 96), "Texting, guarded.", font=font(FONT_BOLD, 78), fill=(255, 255, 255, 255))
    draw.text((98, 204), "An India-first, English-language SMS & MMS app. Open source from v1.1. Developed by Ayush Gupta.",
              font=font(FONT_REG, 27), fill=(*MUTED, 255))
    draw.line([(96, 266), (W - 96, 266)], fill=(56, 72, 130, 255), width=2)

    # Hero icon + wordmark
    hero = icon_tile(340, ss=2)
    bg.alpha_composite(hero, (98, 312))
    draw.text((488, 338), "tela", font=font(FONT_BOLD, 164), fill=(255, 255, 255, 255))
    draw.text((500, 516), "Private texting, made for India.", font=font(FONT_SEMI, 30), fill=(*TEAL_BRIGHT, 255))
    draw.text((500, 570), "Fast  •  On-device spam & fraud shield  •  Encrypted by design",
              font=font(FONT_REG, 24), fill=(*MUTED, 255))
    # Small status pills
    pill_y = 620
    pill_x = 500
    for text in ["ENGLISH  •  INDIA", "OPEN SOURCE FROM v1.1", "DEVELOPED BY AYUSH GUPTA"]:
        f_p = font(FONT_SEMI, 16)
        pb = draw.textbbox((0, 0), text, font=f_p)
        pw = pb[2] - pb[0] + 34
        draw.rounded_rectangle([pill_x, pill_y, pill_x + pw, pill_y + 38], radius=19,
                               fill=(21, 33, 88, 255), outline=(70, 88, 155, 255), width=1)
        draw.text((pill_x + 17, pill_y + 9), text, font=f_p, fill=(225, 232, 255, 255))
        pill_x += pw + 12

    # Palette
    px = 1230
    draw.text((px, 312), "PALETTE", font=font(FONT_SEMI, 21), fill=(*TEAL_BRIGHT, 255))
    swatches = [("Midnight", NAVY_2, "#101A4E"), ("Indigo", INDIGO, "#292EA6"), ("Teal", TEAL, "#10948E"),
                ("Signal", TEAL_BRIGHT, "#2FE3C8"), ("Saffron", SAFFRON, "#FF9A3D"), ("Paper", (244, 246, 252), "#F4F6FC")]
    for i, (name, rgb, hexv) in enumerate(swatches):
        sx = px + (i % 3) * 205
        sy = 354 + (i // 3) * 152
        draw.rounded_rectangle([sx, sy, sx + 176, sy + 86], radius=20, fill=(*rgb, 255),
                               outline=(76, 94, 162, 255), width=2)
        draw.text((sx + 4, sy + 95), name, font=font(FONT_SEMI, 20), fill=(255, 255, 255, 255))
        draw.text((sx + 4, sy + 121), hexv, font=font(FONT_REG, 18), fill=(*MUTED, 255))

    # Mark anatomy list
    draw.text((98, 692), "MARK ANATOMY", font=font(FONT_SEMI, 21), fill=(*TEAL_BRIGHT, 255))
    anatomy = [("01", "Speech bubble", "Conversation is the core shape — white for clarity."),
               ("02", "Threaded t", "A single drawn thread: stem, foot, then crossbar."),
               ("03", "Saffron signal", "A single dot: new-message energy and an India accent.")]
    y = 738
    for num, name, desc in anatomy:
        draw.text((100, y + 2), num, font=font(FONT_BOLD, 22), fill=(*SAFFRON, 255))
        draw.text((152, y - 3), name, font=font(FONT_SEMI, 26), fill=(255, 255, 255, 255))
        draw.text((152, y + 31), desc, font=font(FONT_REG, 21), fill=(*MUTED, 255))
        y += 80

    # Shelf test card on paper background
    draw.text((px, 692), "SHELF TEST", font=font(FONT_SEMI, 21), fill=(*TEAL_BRIGHT, 255))
    card_w, card_h = 520, 226
    light_card = Image.new("RGBA", (card_w, card_h), (244, 246, 252, 255))
    light_card.alpha_composite(icon_tile(132, ss=3), (28, 44))
    light_card.alpha_composite(icon_tile(92, ss=3), (192, 64))
    light_card.alpha_composite(icon_tile(64, ss=3), (312, 78))
    light_card.alpha_composite(icon_tile(44, ss=3), (406, 88))
    ImageDraw.Draw(light_card).text((30, 190), "Tela holds up from 192 px to 44 px.",
                                    font=font(FONT_REG, 19), fill=(38, 46, 92, 255))
    card_mask = Image.new("L", (card_w, card_h), 0)
    ImageDraw.Draw(card_mask).rounded_rectangle([0, 0, card_w - 1, card_h - 1], radius=28, fill=255)
    bg.paste(light_card, (px, 736), card_mask)

    # Storyboard strip
    fw, fh, gap = 300, 214, 36
    strip_w = 5 * fw + 4 * gap
    fx0 = (W - strip_w) // 2
    fy0 = 1046
    draw.text((fx0, 992), "LAUNCH ANIMATION  /  2.6 s  /  20 fps", font=font(FONT_SEMI, 21), fill=(*TEAL_BRIGHT, 255))
    draw.text((fx0 + strip_w, 994), "THREAD  →  BUBBLE  →  IDENTITY  →  SIGNAL  →  WORDMARK",
              font=font(FONT_SEMI, 16), fill=(*MUTED, 255), anchor="ra")
    for i, (t, label) in enumerate(times):
        full = render_launch_frame(360, t, with_text=True, for_gif=False)
        resized = full.resize((fw, int(fw * 1.35)), Image.LANCZOS)
        crop = resized.crop((0, 46, fw, 46 + fh))
        x = fx0 + i * (fw + gap)
        mask = Image.new("L", crop.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle([0, 0, fw - 1, fh - 1], radius=20, fill=255)
        bg.paste(crop, (x, fy0), mask)
        draw.rounded_rectangle([x, fy0, x + fw, fy0 + fh], radius=20, outline=(72, 90, 158, 255), width=2)
        draw.text((x + 4, fy0 + fh + 14), label, font=font(FONT_SEMI, 18), fill=(235, 239, 255, 255))
        draw.text((x + fw - 4, fy0 + fh + 14), f"{t:.2f}s", font=font(FONT_REG, 17),
                  fill=(*MUTED, 255), anchor="ra")

    bg.convert("RGB").save(BRAND / "tela-brand-sheet.png")


def main() -> None:
    BRAND.mkdir(parents=True, exist_ok=True)
    save_svg_sources()
    save_icon_pngs()
    times, _, _ = save_gif_and_storyboard()
    brand_sheet(times)
    print("Brand assets generated:")
    for name in ["tela-logo.svg", "tela-mark.svg", "tela-icon-1024.png", "tela-brand-sheet.png",
                 "tela-launch-animation.gif", "intro-frame-1.png", "intro-frame-5.png"]:
        p = BRAND / name
        print(f"  {p.relative_to(ROOT)}  ({p.stat().st_size:,} bytes)")


if __name__ == "__main__":
    main()
