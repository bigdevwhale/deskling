"""Draws the office staff and the office art with the Codex CLI image tool.

Codex saves images into ~/.codex/generated_images/<session>/; the image of the session named in
the run's output is copied to art/sheets/<id>.png. Already present sheets are skipped.
Pet prompts attach art/ref/nightjar.png (Wildling's moon cat) as the style reference.

    python tools/gen_art.py                 # everything missing
    python tools/gen_art.py secretary room  # only these
"""
import re
import shutil
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
from staff import CLERKS, CLERK_SIG, POSTS  # noqa: E402

OUT = ROOT / "art" / "sheets"
REF = ROOT / "art" / "ref" / "nightjar.png"
GEN = Path.home() / ".codex" / "generated_images"

STYLE = (
    "Style: EXACTLY the style of the attached reference sprite sheet (a moon cat): detailed 16-bit pixel art like a modern cozy indie game, "
    "crisp pixels, clean dark outline, 3-4 tone shading ramps, soft fluffy fur drawn in tufts, cute round proportions, big shiny eyes with a highlight. "
    "Draw a DIFFERENT creature, not the cat from the reference: only copy its art style, outline, shading, size and cuteness. "
    "Use the creature's own colours exactly as described (no green moss or leaves unless described). It is an invented fantasy creature, not a real animal. "
    "Correct anatomy: exactly two eyes, exactly two front paws (arms) and two hind legs, one tail, no extra paws or hands. "
    "Only the accessories described (no extra hats, caps or bags); they stay the same in every cell."
)
OBJ = (
    "Style: detailed 16-bit pixel art like a modern cozy indie game, crisp pixels, clean dark outline, 3-4 tone shading ramps, warm cozy palette. "
    "These are plain inanimate objects: NO faces, NO eyes, NO mouths, NO blush, nothing alive about them."
)
GRID = (
    "Layout: 3 columns x 2 rows of equal square cells on a flat solid pure magenta (#FF00FF) background. "
    "One creature per cell, centered, with clear margin; nothing touches the cell borders. No text, no grid lines, "
    "no shadows on the background, no other objects except those listed."
)
FRAMES = """1) a tiny baby intern: small, round and chibi, big head, sitting, a little unsure
2) young: a bit bigger, curious, one paw raised in a wave, ears up
3) grown up: standing proud and calm, content
4) grown up, {sig}
5) grown up, cheering, jumping with joy
6) grown up, asleep, curled up, peaceful face"""


def pet_prompt(desc, sig):
    return f"""Use your image generation tool to create ONE image. Do nothing else (no file copying).

Image: a sprite sheet for a cozy work-planner app: a little office creature that works in a fairy-tale forest office and grows as its owner gets work done: {desc}.
{STYLE}
{GRID}
Cells, left to right, top to bottom:
{FRAMES.format(sig=sig)}
The same character and palette in every cell (smaller in cells 1 and 2), facing three-quarters right."""


def objects(title, cols, rows, items, style=OBJ):
    listed = ", ".join(f"{i + 1} {t}" for i, t in enumerate(items))
    return f"""Use your image generation tool to create ONE image. Do nothing else (no file copying).

Image: {title}
{style}
Layout: {cols} columns x {rows} rows of equal square cells on a flat solid pure magenta (#FF00FF) background. One object per cell, centered, filling most of the cell, with clear margin; no text, no letters, no numbers, no grid lines, no shadows on the background.
Objects in order (left to right, top to bottom): {listed}."""


SCENE = (
    "Style: detailed 16-bit pixel art like a modern cozy indie game, crisp pixels, clean dark outline, 3-4 tone shading ramps, "
    "warm honey-and-oak palette with green banker's lamp accents and soft afternoon light."
)

OTHER = {
    "room": f"""Use your image generation tool to create ONE image. Do nothing else (no file copying).

Image: a background scene for a cozy work-planner app: the inside of a small office set up in the hollow of a huge old oak tree, seen from the front, side-on like a 2D game. Portrait 2:3.
{SCENE}
The walls are curved living wood with faint tree rings; a big round window high in the middle (its glass is flat solid pure magenta #FF00FF, the sky will be painted later).
Left wall: a tall wooden pigeonhole cabinet with little cubbies holding rolled papers and letters. Right wall: shelves with ring binders and folders, a small empty spot on the wall for a clock.
Middle: a big old wooden writing desk with a green leather top facing us, with an empty wire in-tray, an inkwell, a few papers; a wooden chair behind it.
Bottom: a warm plank floor with a round woven rug in front of the desk.
IMPORTANT: no animals, no creatures, no people, no text, no numbers. Keep clear free spots for creatures: on the rug in front of the desk (centre, the largest), standing on the desk top left end, on the floor by the pigeonhole cabinet (left), on the floor by the shelves (right), on the top shelf, and on the window sill. Nothing alive in the picture.""",
    "eggs": objects("a sprite sheet of 12 decorated eggs for a cozy office app, each egg decorated only by its painted pattern.", 4, 3, [
        "an egg with blue lined-paper pattern", "an egg with a pattern of tiny envelopes", "an egg with red rubber-stamp circles",
        "an egg with silver paperclip pattern", "an egg with dark ink splashes", "an egg with ruler stripes and marks",
        "an egg with yellow sticky-note squares", "an egg tied with a red ribbon bow", "an egg with a burgundy wax seal on its side",
        "an egg with a coffee-bean pattern", "a plain cream egg with a golden swirl", "a glowing golden egg with sparkles"]),
    "icons": objects("a sprite sheet of 16 chunky pixel art icons for a cozy office app's interface.", 4, 4, [
        "a small wooden writing desk with a green lamp", "a wire desk in-tray with papers", "a tear-off desk calendar page with a ring binding (no numbers)", "a cork board with three pinned paper notes",
        "a manila folder", "an open ledger book with columns", "a big silver paperclip", "a wooden rubber stamp with a red handle",
        "a small green frog sitting", "a brown leather suitcase", "a brass hourglass", "a sealed envelope with a red wax seal",
        "a black rotary desk telephone", "a scroll with a red ribbon", "a small chest with a brass lock", "a brass desk bell"]),
    "props": objects("a sprite sheet of 16 office objects for a cozy office app, front view, side-on like a 2D game.", 4, 4, [
        "a wire desk tray with a small red-hot flame label and papers", "a wire desk tray with a golden star label and papers", "a wire desk tray with a blue arrow label and papers", "a wicker waste-paper basket with crumpled paper",
        "an empty cork board in a wooden frame, wide landscape", "a small neat stack of papers", "a tall wobbly dusty stack of papers and folders", "a brown leather travel suitcase with stickers",
        "a lit candle in a brass holder", "a brass hourglass with sand running", "a black rotary desk telephone", "a manila folder tied with string",
        "an open envelope with a letter", "a desk drawer pulled out with green felt and folders inside", "a small wooden pigeonhole cabinet", "a wooden rubber stamp next to a red ink pad"]),
    "stamps": objects("a sprite sheet of 16 rubber-stamp imprints (achievement seals) for a cozy office app, each a round or shield-shaped inked stamp impression with a slightly worn texture, a thick double border, ink colours red, blue, violet, green, black.", 4, 4, [
        "a stamp with a check mark", "a stamp with a frog", "a stamp with a star", "a stamp with a clock face (no numbers)",
        "a stamp with an envelope", "a stamp with a suitcase", "a stamp with a telephone", "a stamp with a rising sun",
        "a stamp with a crescent moon", "a stamp with a crown", "a stamp with a coffee cup", "a stamp with a key",
        "a stamp with a flame", "a stamp with a mountain peak", "a stamp with a laurel wreath", "a stamp with an oak leaf"]),
    "items": objects("a sprite sheet of 16 cozy decorations for a small office in a hollow oak, each a separate object, front view, side-on like a 2D game.", 4, 4, [
        "a tall potted ficus plant", "a green glass banker's desk lamp glowing warmly", "a world globe on a wooden stand", "a shiny copper samovar with a teapot on top",
        "a tall wooden filing cabinet with brass handles", "a wooden coat rack with a hat and a scarf", "a small vintage electric desk fan", "a framed old map pinned to a wall",
        "a vintage typewriter", "a wooden tube radio", "a cozy green leather armchair", "a little potted cactus with a flower",
        "a small bookcase full of books", "a round wall clock with a pendulum (no numbers)", "a framed painting of a forest landscape", "a string of warm fairy lights (horizontal)"]),
}


def image_of(output):
    """The image made in the Codex session named in its output (other sessions may draw at the same time)."""
    m = re.search(r"session id:\s*([0-9a-f-]+)", output)
    if not m:
        return None
    pngs = sorted((GEN / m.group(1)).glob("*.png"), key=lambda p: p.stat().st_mtime)
    return pngs[-1] if pngs else None


def run(job):
    name, prompt, ref = job
    dst = OUT / f"{name}.png"
    if dst.exists():
        print("skip", name, flush=True)
        return
    cmd = [shutil.which("codex.cmd") or shutil.which("codex") or "codex", "exec", "--skip-git-repo-check", "--sandbox", "read-only"]
    if ref:
        cmd += ["-i", str(REF)]
    cmd += ["-"]
    for attempt in range(2):
        r = subprocess.run(cmd, input=prompt, text=True, encoding="utf-8", errors="replace", capture_output=True, cwd=str(ROOT))
        p = image_of((r.stdout or "") + (r.stderr or ""))
        if p is not None:
            shutil.copy(p, dst)
            print("ok", name, flush=True)
            return
    print("FAIL", name, (r.stdout or "")[-300:], (r.stderr or "")[-300:], flush=True)


def jobs():
    out = [(k, pet_prompt(v[3], v[4]), True) for k, v in POSTS.items()]
    out += [(k, v, False) for k, v in OTHER.items()]
    out += [(k, pet_prompt(v[3], CLERK_SIG), True) for k, v in CLERKS.items()]
    return out


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    want = sys.argv[1:]
    todo = [j for j in jobs() if not want or j[0] in want]
    with ThreadPoolExecutor(3) as ex:
        list(ex.map(run, todo))


if __name__ == "__main__":
    main()
