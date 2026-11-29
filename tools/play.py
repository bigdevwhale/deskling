"""Builds the Google Play graphics in docs/google-play/graphics from the README screenshots.

    python tools/play.py

Takes docs/screenshots/<lang>/<n>-<name>.png (1179x2619 renders of the demo, RenderScreens) and writes the 512 px
icon, the 1024x500 feature graphics, the 1600x900 launch posts and eight 1080x1920 captioned screenshots per language.
Play wants screenshots no longer than twice their width, so each screen runs off the bottom edge under its caption.
The look is the office's: the sage wall of the oak-hollow office with its wainscot stripes, captions in PT Serif ink
with a handwritten Caveat line in stamp red, each screen laid on the wall like a sheet of letter paper held by a
paperclip. The banner and the post are the office itself with the staff on the floor.
Needs `pip install pillow`.
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageEnhance, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs/google-play/graphics"
SHOTS = ROOT / "docs/screenshots"
RES = ROOT / "app/src/main/res"
ART = RES / "drawable-nodpi"
SERIF = RES / "font/pt_serif_bold.ttf"
HAND = RES / "font/caveat_bold.ttf"
BOLD = RES / "font/nunito_bold.ttf"

# The light palette (ui/theme/Theme.kt): cream paper, brown-black ink, banker's-lamp green, stamp-pad red, oak;
# the wall is the office's sage green, the icon's ink blue its background.
WALL = (0x9D, 0xB5, 0x92)
WALL_DEEP = (0x6F, 0x8C, 0x68)
PAPER = (0xFF, 0xFC, 0xF6)
CREAM = (0xF5, 0xEE, 0xE1)
INK = (0x2E, 0x27, 0x21)
GREEN = (0x2F, 0x6B, 0x4F)
GREEN_DEEP = (0x1F, 0x4A, 0x36)
RED = (0xB5, 0x41, 0x3A)
WOOD = (0x6B, 0x44, 0x26)
ICON_BG = (0x2D, 0x43, 0x63)

NAME = {"en": "Deskling", "ru": "Deskling"}
LINES = {
    "en": ("Work tasks and time tracking", "with a small office of pet clerks"),
    "ru": ("Рабочие дела и учёт времени", "с маленькой конторой зверьков"),
}

# The order in the store and the caption: a line or two in serif, one by hand.
PAGES = [
    ("1-today", ("One task on the desk", "at a time"), "the hardest one first",
     ("Одно дело на столе", "за раз"), "и первым – самое трудное"),
    ("6-capture", ("Write it the way", "you say it"), "«call Peters tomorrow at 3pm»",
     ("Пишите так,", "как говорите"), "«позвонить Петрову завтра в 15:00»"),
    ("2-tasks", ("Every client and project", "has its own clerk"), "and the clerk grows with every task",
     ("У каждого клиента и проекта", "свой сотрудник"), "и он растёт с каждым делом"),
    ("4t-time", ("Time tracking:", "where did the week go?"), "and what it earned at your rate",
     ("Учёт времени:", "куда ушла неделя?"), "и сколько она принесла по ставке"),
    ("3-trays", ("Sort by importance:", "plan, now, later, hand off"), "drag a slip to another tray",
     ("По важности: в план,", "сейчас, потом, поручить"), "перетащите листок в другой лоток"),
    ("7-brief", ("A morning briefing", "to start the day"), "sort the inbox one by one",
     ("Утренняя летучка", "перед началом дня"), "разобрать входящие по одному"),
    ("4-office", ("The office grows", "from a booth to a department"), "furniture, staff and paperclips",
     ("Контора растёт:", "от будки до департамента"), "мебель, штат и скрепки"),
    ("8-review", ("A Friday review", "of the week"), "done, overdue and what's next",
     ("Пятничная планёрка:", "итоги недели"), "сделано, хвосты и что дальше"),
]

# The staff on the banner's floor: drawable, x as a fraction of the width, height as a fraction of the height.
FLOOR = [("pet_courier_4", .60, .40), ("pet_secretary_4", .76, .50), ("pet_clockmaker_4", .92, .42)]


def font(path, size):
    return ImageFont.truetype(str(path), size)


def fit(path, text, size, width):
    while size > 20 and font(path, size).getlength(text) > width:
        size -= 2
    return font(path, size)


def art(name, height=None, width=None):
    im = Image.open(ART / f"{name}.webp").convert("RGBA")
    k = height / im.height if height else width / im.width
    return im.resize((max(1, round(im.width * k)), max(1, round(im.height * k))), Image.LANCZOS)


def wall(W, H):
    """The office wall: sage paint with faint wallpaper stripes, a dark wainscot rail low down and a soft vignette."""
    g = Image.new("RGBA", (W, H), WALL + (255,))
    d = ImageDraw.Draw(g)
    stripe = tuple(round(c * .955) for c in WALL) + (255,)
    for x in range(0, W, 54):
        d.rectangle((x, 0, x + 18, H), fill=stripe)
    mask = Image.new("L", (W, H), 150)
    ImageDraw.Draw(mask).ellipse((-W * .3, -H * .15, W * 1.3, H * .95), fill=0)
    g.paste(Image.new("RGBA", (W, H), WALL_DEEP + (255,)), (0, 0), mask.filter(ImageFilter.GaussianBlur(min(W, H) / 4)))
    # the lamp's warm light at the top, where the caption sits
    light = Image.new("L", (W, H), 0)
    ImageDraw.Draw(light).ellipse((W * .1, -H * .12, W * .9, H * .2), fill=90)
    g.paste(Image.new("RGBA", (W, H), (0xFF, 0xF1, 0xC8, 255)), (0, 0), light.filter(ImageFilter.GaussianBlur(W / 8)))
    return g


def rounded(im, r):
    mask = Image.new("L", im.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, im.width - 1, im.height - 1), r, fill=255)
    out = im.convert("RGBA")
    out.putalpha(mask)
    return out


def shadow(g, box, r, blur=26, off=(6, 18), alpha=110):
    x0, y0, x1, y1 = box
    pad = blur * 3
    sh = Image.new("RGBA", (x1 - x0 + 2 * pad, y1 - y0 + 2 * pad), (0, 0, 0, 0))
    ImageDraw.Draw(sh).rounded_rectangle((pad, pad, pad + x1 - x0, pad + y1 - y0), r, fill=(30, 22, 12, alpha))
    g.alpha_composite(sh.filter(ImageFilter.GaussianBlur(blur)), (x0 - pad + off[0], y0 - pad + off[1]))


def sprite(g, im, xy, blur=8, alpha=90):
    """A cut-out with a soft shadow under it."""
    sh = Image.new("RGBA", (im.width + 4 * blur, im.height + 4 * blur), (0, 0, 0, 0))
    sh.paste((30, 22, 12, 255), (2 * blur, 2 * blur), im.split()[3].point(lambda v: v * alpha // 255))
    g.alpha_composite(sh.filter(ImageFilter.GaussianBlur(blur)), (round(xy[0]) - 2 * blur + 3, round(xy[1]) - 2 * blur + 8))
    g.alpha_composite(im, (round(xy[0]), round(xy[1])))


def sheet(g, im, x, y, border=18, r=40):
    """A screen laid on the wall as a sheet of letter paper: a cream border, a shadow and a thin ink edge."""
    w, h = im.width + 2 * border, im.height + 2 * border
    shadow(g, (x, y, x + w, y + h), r + border)
    page = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    ImageDraw.Draw(page).rounded_rectangle((0, 0, w - 1, h - 1), r + border, fill=PAPER + (255,), outline=(0xC9, 0xBC, 0xA5, 255), width=3)
    page.alpha_composite(rounded(im, r), (border, border))
    g.alpha_composite(page, (x, y))


def screenshot(src, lines, sub, tilt):
    W, H = 1080, 1920
    g = wall(W, H)
    d = ImageDraw.Draw(g)
    f = min((fit(SERIF, l, 80, W - 120) for l in lines), key=lambda x: x.size)
    y = 92
    for l in lines:
        d.text((W / 2, y), l, font=f, fill=INK, anchor="ma")
        y += round(f.size * 1.14)
    hf = fit(HAND, sub, 64, W - 140)
    d.text((W / 2, y + 10), sub, font=hf, fill=RED, anchor="ma")
    top = y + 10 + hf.size + 84
    im = Image.open(src).convert("RGB")
    w = 840
    im = im.resize((w, round(im.height * w / im.width)), Image.LANCZOS)
    x = (W - w - 36) // 2
    # only the top shows: the screen runs on past the bottom edge
    sheet(g, im.crop((0, 0, w, H - top + 80)), x, top)
    # the paperclip over the sheet's rounded top corner, where the screens have nothing
    clip = art("ic_clip", 130).rotate(30 * tilt, resample=Image.BICUBIC, expand=True)
    cx = x + 10 if tilt > 0 else x + w + 26
    sprite(g, clip, (cx - clip.width / 2, top + 4 - clip.height / 2), blur=5, alpha=80)
    return g.convert("RGB")


def icon_square(size):
    """The adaptive icon flattened: the visible middle two thirds of the 108 dp foreground on the ink-blue background."""
    fg = Image.open(ART / "ic_launcher_fg.webp").convert("RGBA")
    s = fg.width
    bg = Image.new("RGBA", (s, s), ICON_BG + (255,))
    bg.alpha_composite(fg)
    k = s * 72 // 108
    o = (s - k) // 2
    return bg.crop((o, o, o + k, o + k)).resize((size, size), Image.LANCZOS)


def logo(size):
    """The icon as a launcher shows it: a rounded square."""
    sq = icon_square(size)
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size - 1, size - 1), size * .22, fill=255)
    sq.putalpha(mask)
    return sq


def office(W, H):
    """The office (wall, window, desk and the chequered floor), cropped to W x H, with three of the staff on the floor."""
    bg = Image.open(ART / "room_bg.webp").convert("RGB")
    k = W / bg.width
    bg = bg.resize((W, round(bg.height * k)), Image.LANCZOS)
    floor_src = round(bg.height * .78)  # a little into the chequered floor
    y = max(0, min(bg.height - H, floor_src - H))
    g = bg.crop((0, y, W, y + H)).convert("RGBA")
    floor = floor_src - y
    for name, fx, fh in FLOOR:
        p = art(name, int(H * fh))
        px, py = int(W * fx - p.width / 2), floor - p.height
        sh = Image.new("RGBA", g.size, (0, 0, 0, 0))
        ImageDraw.Draw(sh).ellipse((px + p.width * .14, floor - H * .025, px + p.width * .86, floor + H * .02), fill=(0, 0, 0, 110))
        g.alpha_composite(sh.filter(ImageFilter.GaussianBlur(5)))
        g.alpha_composite(p, (px, py))
    return g


def shade(g, until, strength=242):
    """Cream paper from the left edge, solid for the first half and fading out smoothly by `until`, for the text."""
    mask = Image.new("L", g.size, 0)
    d = ImageDraw.Draw(mask)
    for x in range(until):
        t = max(0., (x / until - .5) / .5)
        d.line([(x, 0), (x, g.height)], fill=round(strength * (1 - t * t * (3 - 2 * t))))
    g.paste(Image.new("RGBA", g.size, CREAM + (255,)), (0, 0), mask)


def props(g, x, y, h):
    for n in ("prop_stamper", "ic_clip", "prop_hourglass", "prop_letter"):
        p = art(n, h)
        sprite(g, p, (x, y), blur=4, alpha=70)
        x += p.width + round(h * .4)


def banner(lang, W, H, scale):
    g = office(W, H)
    shade(g, round(W * .62))
    s = lambda v: round(v * scale)
    g.alpha_composite(logo(s(108)), (s(52), s(52)))
    d = ImageDraw.Draw(g)
    name = NAME[lang]
    d.text((s(182), s(106)), name, font=fit(SERIF, name, s(70), s(340)), fill=INK, anchor="lm")
    d.line((s(56), s(204), s(210), s(204)), fill=GREEN, width=s(5))
    lines = LINES[lang]
    f = min((fit(BOLD, l, s(32), s(440)) for l in lines), key=lambda x: x.size)
    d.text((s(54), s(230)), lines[0], font=f, fill=INK)
    hf = fit(HAND, lines[1], s(44), s(460))
    d.text((s(54), s(230) + f.size + s(10)), lines[1], font=hf, fill=RED)
    return g, d, s


def feature(lang):
    g, d, s = banner(lang, 1024, 500, 1)
    props(g, 58, 372, 64)
    g.convert("RGB").save(OUT / f"feature-graphic-{lang}.png", optimize=True)


def post(lang):
    """The launch post: the banner's look at 1600x900, with a «now on Google Play» plaque."""
    g, d, s = banner(lang, 1600, 900, 1.5)
    plaque = "Now on Google Play" if lang == "en" else "Теперь в Google Play"
    pf = font(BOLD, 46)
    tw = int(pf.getlength(plaque))
    px, py, ph = 84, 650, 96
    d.rounded_rectangle((px, py + 8, px + tw + 96, py + ph + 8), 48, fill=GREEN_DEEP)
    d.rounded_rectangle((px, py, px + tw + 96, py + ph), 48, fill=GREEN)
    d.text((px + 48, py + ph // 2), plaque, font=pf, fill=PAPER, anchor="lm")
    g.convert("RGB").save(OUT / f"post-{lang}.png", optimize=True)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    # Play wants a full square and rounds the corners itself.
    icon_square(512).convert("RGB").save(OUT / "icon-512.png", optimize=True)
    for lang in ("en", "ru"):
        feature(lang)
        post(lang)
        folder = OUT / f"screenshots-{lang}"
        folder.mkdir(exist_ok=True)
        for i, (name, en, en_sub, ru, ru_sub) in enumerate(PAGES, 1):
            lines, sub = (en, en_sub) if lang == "en" else (ru, ru_sub)
            shot = screenshot(SHOTS / lang / f"{name}.png", lines, sub, 1 if i % 2 else -1)
            shot.save(folder / f"{i}.png", optimize=True)
    print("done:", OUT)


if __name__ == "__main__":
    main()
