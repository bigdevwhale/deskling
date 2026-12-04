"""The office staff: six fixed posts and eighteen clerks for projects (single source for the art prompts and the catalogue).

Each entry: id -> (ru name of the post/kind, en, colour hex, creature description, signature pose "at work").
"""

POSTS = {
    "secretary": ("Секретарь", "Secretary", 0xC98A5A,
        "a small round fluffy creature with cream and cinnamon fur, long soft drooping ears tied back with a little red ribbon, "
        "a fluffy tail, round brass spectacles on its nose, a tiny clipboard with a pencil held in its front paws; NO hat, NO cap, NO bag",
        "writing on its clipboard with the pencil, glasses glinting, very focused"),
    "courier": ("Курьер", "Courier", 0xD9622B,
        "a slim quick creature like a cross between a fox and a swift bird, rust-orange fur with white chest, small swept-back wing-like ears, "
        "a flat cap, a brown leather messenger bag across its body, a long brush tail",
        "running fast holding an envelope, cap tilted, dust puff behind its feet"),
    "archivist": ("Архивариус", "Archivist", 0x8A8F9C,
        "an old, slow, gentle creature with a small round shell on its back like a tortoise and soft grey moth-like fuzzy fur, feathery antennae, "
        "a knitted mustard cardigan, a pince-nez on a chain",
        "holding up a dusty old folder tied with string, blowing dust off it"),
    "clockmaker": ("Часовщик", "Clockmaker", 0x3E7C8C,
        "a small neat creature with teal-blue velvet fur, big round ears, a jeweller's loupe over one eye, a tail that ends in a tiny hourglass shape, "
        "a leather apron with a pocket watch chain",
        "holding up a brass pocket watch and checking the time through the loupe"),
    "accountant": ("Счетовод", "Accountant", 0x5E8A4A,
        "a plump calm creature with moss-green fur and a cream belly, small round ears, a green eyeshade visor, striped sleeve garters on its arms, "
        "a stubby tail",
        "flicking beads on a wooden abacus, very pleased"),
    "watchman": ("Сторож", "Watchman", 0x4A4F7A,
        "a tall-eared sleepy night creature with dusky indigo fur, big gentle eyes, a long scarf, a ring of big brass keys on its belt, "
        "a soft round body",
        "holding up a glowing oil lantern and a ring of keys, ready to lock up"),
    # #28: the grumpy one who stays when you work late or at the weekend
    "nightguard": ("Ночной сторож", "Night guard", 0x6A5A78,
        "a stocky grumpy old night creature with shaggy charcoal-grey fur with a plum tint, bushy frowning eyebrows, a droopy walrus moustache of fur, "
        "small round ears, a thick knitted grey sweater with patched elbows, a peaked watchman's cap, a big enamel mug of tea",
        "grumbling on a night round, holding a lit candle lantern and the enamel mug of tea, frowning, eyebrows down"),
}

# Clerks: one per project folder.
CLERKS = {
    "inky": ("Чернильник", "Inkling clerk", 0x2F4A7A, "a round creature with deep ink-blue fur speckled with tiny white dots, a quill feather stuck behind one ear, a little bow tie"),
    "clip": ("Скрепыш", "Clipper", 0xA7B3BF, "a small silver-grey fluffy creature with ears bent like paperclips, a striped tie"),
    "stamp": ("Штемпель", "Stamper", 0xB5413A, "a chubby brick-red creature with a flat square head tuft like a rubber stamp, a white shirt collar"),
    "folder": ("Папкин", "Folder", 0xE0A33A, "a mustard-yellow creature with big flat ears that fold like a paper folder, a little name badge"),
    "memo": ("Стикер", "Sticky", 0xF2C94C, "a lemon-yellow square-ish fluffy creature with a curled-up fringe like a sticky note corner, round cheeks"),
    "ledger": ("Гроссбух", "Ledger", 0x6B4A2E, "a sturdy walnut-brown creature with a ridge of fur like book spine bands, small horns, a waistcoat"),
    "seal": ("Сургучик", "Wax", 0x9C2F45, "a burgundy creature with glossy fur and a round flat tail like a wax seal, a gold chain"),
    "pin": ("Кнопка", "Pushpin", 0xD94F7A, "a pink round creature with a single round tuft on top like a pushpin head, tiny paws"),
    "twine": ("Бечёвка", "Twine", 0xC2A27A, "a sandy creature with long wavy fur that looks like coiled twine, a parcel tag on a string around its neck"),
    "lamp": ("Абажур", "Lampshade", 0x7FA36A, "a sage-green creature with a wide bell-shaped fur hood like a desk lamp shade, a warm glowing nose"),
    "abacus": ("Костяшка", "Bead", 0x8E6FB0, "a lilac creature with a row of round bead-like spots along its back, long whiskers"),
    "eraser": ("Ластик", "Eraser", 0xE88C8C, "a soft salmon-pink creature, very rounded and squishy like an eraser, a blue stripe across its middle"),
    "carbon": ("Копирка", "Carbon", 0x3A3A48, "a sleek charcoal-black creature with violet-tinted glossy fur, pointed ears, a white shirt cuff on each wrist"),
    "telegram": ("Телеграмма", "Telegram", 0x5FA8C8, "a sky-blue creature with long thin antenna-like ears with little round tips, a ticker-tape scarf"),
    "envelope": ("Конвертик", "Envelope", 0xEDE3CF, "a cream-white creature with a pointed triangular flap of fur on its back like an envelope, a red wax dot on the flap"),
    "ruler": ("Линеечка", "Ruler", 0x4FA39A, "a long slim teal creature with neat stripes along its tail like ruler marks, a straight posture"),
    "blotter": ("Промокашка", "Blotter", 0xB8C978, "a pale lime-green fluffy creature with soft ink blots on its fur, a beret"),
    "coffee": ("Кофейник", "Coffee", 0x8A5A3C, "a cocoa-brown creature with a curly steam-like tuft on its head, a tiny white mug always nearby"),
}

CLERK_SIG = "sorting papers into a neat stack, very busy and pleased"
