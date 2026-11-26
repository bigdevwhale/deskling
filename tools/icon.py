"""The launcher icon: a case folder tied with twine and the red «done» seal on it, on ink blue – a thing, not a creature,
so it doesn't look like the other pet apps. Writes the adaptive foreground, the background colour and docs/logo.png.

    python tools/icon.py
"""
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ART = ROOT / "app/src/main/res/drawable-nodpi"
BG = (45, 67, 99, 255)  # icon_bg: ink blue

def art(name):
    return Image.open(ART / f"{name}.webp").convert("RGBA")

def fit(im, w):
    return im.resize((w, round(im.height * w / im.width)), Image.LANCZOS)

# the foreground on the adaptive canvas (432 px = 108 dp); the safe circle is the middle 66 %
fg = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
folder = fit(art("prop_folder"), 232)
fg.alpha_composite(folder, ((432 - folder.width) // 2 - 10, (432 - folder.height) // 2 - 14))
seal = fit(art("stamp_0"), 120).rotate(-12, resample=Image.BICUBIC, expand=True)
fg.alpha_composite(seal, (432 // 2 + 30 - seal.width // 2, 432 // 2 + 52 - seal.height // 2))
ART.joinpath("ic_launcher_fg.webp").unlink(missing_ok=True)
fg.save(ART / "ic_launcher_fg.webp", "WEBP", lossless=True)

# the background colour
colors = ROOT / "app/src/main/res/values/colors.xml"
s = colors.read_text(encoding="utf-8")
import re
s = re.sub(r'<color name="icon_bg">#[0-9A-Fa-f]{6}</color>', '<color name="icon_bg">#%02X%02X%02X</color>' % BG[:3], s)
colors.write_text(s, encoding="utf-8")

# the logo for the site and the README
logo = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
m = Image.new("L", (512, 512), 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, 511, 511), 112, fill=255)
logo.paste(Image.new("RGBA", (512, 512), BG), (0, 0), m)
big = fg.resize((512 * 432 // 330, 512 * 432 // 330), Image.LANCZOS)
logo.alpha_composite(big, ((512 - big.width) // 2, (512 - big.height) // 2))
(ROOT / "docs").mkdir(exist_ok=True)
logo.save(ROOT / "docs/logo.png")
print("icon ok")
