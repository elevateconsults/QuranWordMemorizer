"""Splits each printed word into its joined letters and the word inside, with a short meaning for each.

The split comes from the Quranic Arabic Corpus. The letters shown always come from the printed text.
"""
import re, unicodedata

# What the letters joined to the front mean, by the corpus's tag and letter.
# key: which lesson it belongs to. words: how the English may put it, taken off the front of the word's meaning.
FRONT = {
    ("CONJ", "و"): ("wa", "and", ["and", "but"]), ("REM", "و"): ("wa", "and", ["and", "but"]),
    ("CIRC", "و"): ("wa", "while", ["while", "and", "when"]), ("SUP", "و"): ("wa", "and", ["and"]),
    ("COM", "و"): ("wa", "and", ["and"]), ("P", "و"): ("wa", "by (an oath)", ["by", "and by", "and"]),
    ("CONJ", "ف"): ("fa", "so, then", ["so", "then", "and", "and so", "but"]),
    ("REM", "ف"): ("fa", "so, then", ["so", "then", "and", "but", "for"]),
    ("RSLT", "ف"): ("fa", "then, so", ["then", "so", "and", "but"]),
    ("SUP", "ف"): ("fa", "so, then", ["then", "so", "and", "but"]),
    ("CAUS", "ف"): ("fa", "so, then", ["so", "then", "lest", "so that", "and"]),
    ("P", "ب"): ("bi", "with, in, by", ["with", "in", "by", "of", "for", "to", "at", "because of", "on", "about"]),
    ("P", "ل"): ("li", "for, to", ["for", "to", "belongs to", "belong to", "of"]),
    ("PRP", "ل"): ("li", "so that, to", ["so that", "that", "to", "so"]),
    ("IMPV", "ل"): ("li_let", "let", ["let"]),
    ("EMPH", "ل"): ("la", "surely", ["surely", "indeed", "certainly", "verily", "definitely", "truly"]),
    ("P", "ك"): ("kaf", "like, as", ["like", "as"]), ("FUT", "س"): ("sa", "will, soon", []),
    ("P", "ت"): ("ta_oath", "by (an oath)", ["by"]), ("INTG", "أ"): ("a", "makes a question", []),
    ("EQ", "أ"): ("a", "whether", ["whether"]), ("VOC", "ي"): ("ya", "O", ["o"]), ("DET", "ال"): ("al", "the", ["the"]),
}
# Joined pronouns: (who, as an object or after a small word, before a noun's meaning, doing the action).
PRONOUN = {
    "1S": ("i_me", "me", "my", "I"), "1P": ("na", "us", "our", "we"),
    "2MS": ("ka", "you", "your", "you"), "2FS": ("ki", "you (to a woman)", "your (to a woman)", "you (to a woman)"),
    "2MP": ("kum", "you all", "your (all)", "you all"), "2FP": ("kunna", "you (women)", "your (women)", "you (women)"),
    "2D": ("kuma", "you two", "your (two)", "you two"), "3MS": ("hu", "him, it", "his, its", "he, it"),
    "3FS": ("ha", "her, it", "her, its", "she, it"), "3MP": ("hum", "them", "their", "they"),
    "3FP": ("hunna", "them (women)", "their (women)", "they (women)"), "3D": ("huma", "them both", "their (both)", "they both"),
    "3MD": ("huma", "them both", "their (both)", "they both"), "3FD": ("huma", "them both", "their (both)", "they both"),
}
AFTER_THESE_IT_ACTS = ("إِنّ", "أَنّ", "كَأَنّ", "لَعَلّ", "لٰكِنّ", "لَيْت")
DOER_KEYS = {"1S": "tu", "1P": "na_we", "2MS": "ta", "2MP": "tum", "3MP": "u"}
DOER_LETTERS = {"وا", "ون", "و", "ت", "تم", "تمو", "تما", "تن", "نا", "ا", "ن", "ان", "تا", "ى", "ي", "ين", "ءو"}
ENGLISH = {"1": "me|us|i|we|my|our|mine|ours", "2": "you|your|yours|yourselves|yourself",
           "3": "him|her|it|them|his|its|their|theirs|he|she|they|himself|themselves|itself|herself"}
SHADDA, DAGGER = "\u0651", "\u0670"

def is_letter(c): return unicodedata.category(c) == "Lo"
def letters(s): return "".join(c for c in s if is_letter(c))

def cut(text, forms):
    """The printed text cut where the corpus cuts it, or None if they disagree."""
    forms = [f.replace("\u0621\u064e\u0627", "\u0623\u0653") if "\u0623\u0653" in text or "\u0623\u064e\u0653" in text else f for f in forms]
    counts = [len(letters(f)) for f in forms]
    if sum(counts) != len(letters(text)): return None
    out, at = [], 0
    for i, n in enumerate(counts):
        start, seen = at, 0
        last = i == len(counts) - 1
        while at < len(text) and (last or seen < n or not is_letter(text[at])):
            # A hamza on a stroke begins the next part.
            if not last and seen == n and text[at] == "\u0640" and "\u0654" in text[at:at + 3]: break
            if is_letter(text[at]): seen += 1
            at += 1
        out.append(text[start:at])
    return out

def tidy(piece):
    """A piece that stands alone doesn't need the doubling that joining gave its first letter."""
    p = re.sub("^\u0640([\u064b-\u0650]?)\u0654", "\u0621\\1", piece).lstrip("\u0640")
    return re.sub("^(.[\u064b-\u0650]?)\u0651", r"\1", p)

def plain_meaning(g):
    """Without the words translators add in brackets, unless nothing else is left."""
    for drop in (r"\([^)]*\)|\[[^\]]*\]", r"[()\[\]]"):
        s = re.sub(r"\s+", " ", re.sub(drop, "", g)).strip(" ,.;:-")
        if s: return s
    return g

def take_front(meaning, options):
    low = meaning.lower()
    for o in sorted(options, key=len, reverse=True):
        if low.startswith(o + " "): return meaning[len(o) + 1:].strip()
    return None

def split(text, segments, gloss):
    """[(lesson key, or '' for the word inside, length in the printed text, shown, meaning)], or [] with nothing joined."""
    merged = []  # letters that only make sense as part of the word inside stay with it
    for s in segments:
        tag = s["features"].split("|")[0]
        lemma = (re.search(r"LEM:([^|]+)", s["features"]) or [None, ""])[1]
        kind = "word"
        if s["seg_type"] == "PREF" and (tag, lemma) in FRONT: kind = (tag, lemma)
        elif s["seg_type"] == "SUFF" and tag == "PRON": kind = "pronoun"
        elif s["seg_type"] == "STEM" and tag == "PRON" and merged and merged[-1][0] in (("P", "ل"), ("P", "ب"), ("P", "ك")): kind = "pronoun"
        who = s["features"].split("|")[-1] if kind == "pronoun" else None
        if kind == "word" and merged and merged[-1][0] == "word":
            merged[-1][1] += s["form"]
            if s["seg_type"] == "STEM": merged[-1][3] = s
        else: merged.append([kind, s["form"], who, s])
    if len(merged) < 2: return []
    pieces = cut(text, [m[1] for m in merged])
    if pieces is None: return []
    stem = next((m[3] for m in merged if m[0] == "word"), None)
    rest, out = plain_meaning(gloss), []
    for i, ((kind, form, who, seg), piece) in enumerate(zip(merged, pieces)):
        if isinstance(kind, tuple):
            key, meaning, words = FRONT[kind]
            shorter = take_front(rest, words)
            if shorter: rest = shorter
            out.append([key, len(piece), tidy(piece), meaning])
        elif kind == "pronoun":
            key, obj, own, doer = PRONOUN[who]
            f = stem["features"].split("|") if stem else []
            verb = stem is not None and stem["pos"] == "V"
            first = not any(m[0] == "pronoun" for m in merged[:i])
            same = {"3MD": "3D", "3FD": "3D"}
            person = next((x for x in f if re.fullmatch(r"[123][MF]?[SDP]?D?", x)), "")
            doing = verb and first and letters(form) in DOER_LETTERS and person[:1] == who[:1] and person[-1:] == who[-1:]
            shown = tidy(piece)
            if who == "1S" and not letters(piece): shown = "ي"
            if who == "1P" and re.match("\u0646[\u064b-\u0650]?\u0651", piece) and out: out[-1][2] += "\u0646"
            if who == "1P" and letters(piece) in ("ا", "ن"):
                shown = "نَا"
                # kunna is kun + na: the doubled n belongs to both.
                if out and letters(piece) == "ا" and not (stem and SHADDA in re.search(r"LEM:([^|]+)", stem["features"])[1][-2:]):
                    out[-1][2] = re.sub("\u0651[\u064b-\u0650]?$|[\u064b-\u0650]\u0651$", "", out[-1][2])
            if doing:
                key = DOER_KEYS.get(who, "other")
                # A group's "waw" is the same for "they" and "you all".
                if who == "2MP" and not letters(form).startswith("ت"): key = "u"
                rest = re.sub(r"^((have|did|do|are|will|would) )?(i|we|you|they|she|he) ", "", rest, flags=re.I) or rest
                out.append([key, len(piece), shown, doer])
            else:
                owned = re.search(r"\b(my|our|your|his|her|its|their)\b", rest, re.I)
                noun = not verb and bool(owned) and not re.search(rf"\b(me|us|you|him|it|them)$", rest, re.I)
                if not owned and not verb and stem is not None and stem["pos"] == "N" and \
                        not re.search(rf"\b(me|us|you|him|her|it|them|himself|themselves)$", rest, re.I): noun = True
                lemma = (re.search(r"LEM:([^|]+)", stem["features"]) or ["", ""])[1] if stem else ""
                if lemma in AFTER_THESE_IT_ACTS: obj = doer
                out.append([key, len(piece), shown, own if noun else obj])
                people = ENGLISH[who[0]]
                if noun: rest = re.sub(rf"\b({people})\b ?", "", rest, count=1, flags=re.I).strip() or rest
                else: rest = re.sub(rf"[ ,]+({people})( all| both| two)?$", "", rest, flags=re.I).strip() or rest
        else:
            shown = tidy(piece)
            if letters(piece).startswith("لذ"): shown = "\u0671" + piece  # li-lladhina is written without its alef
            out.append(["", len(piece), shown, None])
    for o in out:
        if o[3] is None:
            itself = stem is not None and stem["pos"] == "PRON"
            lonely = not itself and re.fullmatch("|".join(ENGLISH.values()) + "|the|and|therein|thereof", rest or "the", re.I)
            o[3] = None if lonely else rest
    for a, b in zip(out, out[1:]):
        # The night is printed with one l for "the" and for the word itself.
        doubled = re.search("\u0644(\u0651[\u064b-\u0650]|[\u064b-\u0650]\u0651)$", a[2]) if a[0] == "al" else None
        if doubled:
            b[2] = "\u0644" + doubled[1].replace(SHADDA, "") + b[2]
            a[2] = a[2][:doubled.start() + 1]
    return out

NO_SOUND = dict.fromkeys([0x6e1, 0x652, 0x653, 0x6e2, 0x6ed, 0x640, 0x6e5, 0x6e6])

def spelling(text):
    """The same for two printings of one word that differ only in how it runs on into the next word."""
    s = text.translate({**NO_SOUND, 0x8f0: 0x64b, 0x8f1: 0x64c, 0x8f2: 0x64d, 0x657: 0x64b, 0x65e: 0x64c, 0x656: 0x64d})
    return re.sub("^(.[\u064b-\u0650]?)\u0651", r"\1", s)

def shape(text):
    """A word without its case ending, to see whether it looks like its base word."""
    s = spelling(text.replace("\u0622", "\u0627")).replace("\u0649\u0670", "\u0649").replace("\u0671", "\u0627").replace(DAGGER, "\u0627")
    s = re.sub("[\u064b\u064e]\u0649", "\u0649", s.replace("\u0621\u064e\u0627", "\u0623"))
    return re.sub("[\u064b-\u0652]+\u0627?[\u064b-\u0652]*$", "", re.sub("\u064e\u0627", "\u0627", s))

# The lesson on joined letters: key, where it joins, how it looks, meaning, a plain explanation,
# and words one of which must be in an example's English.
LESSON = [
    ("wa", "front", "وَ", "and", "The most common letter of all. It joins to the front of any word.", "and"),
    ("fa", "front", "فَ", "so, then", "One thing follows another.", "so then"),
    ("al", "front", "ٱلْ", "the", "The l is often silent, and the next letter is doubled instead.", "the"),
    ("bi", "front", "بِ", "with, in, by", "The word after it tells you which one fits.", "with in by"),
    ("li", "front", "لِ", "for, to", "Before \"him\" or \"you\" it sounds like la.", "for to"),
    ("kaf", "front", "كَ", "like, as", "At the front it compares. At the end the same letter means you.", "like as"),
    ("la", "front", "لَ", "surely", "It makes the meaning stronger.", "surely indeed certainly"),
    ("sa", "front", "سَ", "will, soon", "It moves an action into the future.", "will soon"),
    ("a", "front", "أَ", "a question", "It turns the sentence into a question.", "did do have is are not"),
    ("ya", "front", "يَا", "O", "Used to call someone.", "o"),
    ("ka", "end", "كَ", "you, your", "Speaking to one person. In Ad-Duha Allah speaks to the Prophet with it.", "you your"),
    ("kum", "end", "كُمْ", "you all, your", "Speaking to a group.", "you your"),
    ("hu", "end", "هُ", "him, his, it", "It sounds like hi after an i sound.", "him his it"),
    ("ha", "end", "هَا", "her, it", "Also used for many things at once.", "her it its"),
    ("hum", "end", "هُمْ", "them, their", "It sounds like him after an i sound.", "them their"),
    ("na", "end", "نَا", "us, our", "Often heard in du\u2019a: our Lord.", "us our"),
    ("i_me", "end", "ي", "me, my", "After an action it is ni.", "me my"),
    ("hunna", "end", "هُنَّ", "them, their (women)", "Speaking about a group of women.", "them their"),
    ("huma", "end", "هُمَا", "both of them", "Speaking about two.", "them both their"),
    ("u", "doer", "وا", "they, you all", "A group is doing it. In the present it is often una.", "they"),
    ("na_we", "doer", "نَا", "we", "We did it. It looks the same as us.", "we"),
    ("tum", "doer", "تُمْ", "you all", "You all did it.", "you"),
    ("ta", "doer", "تَ", "you", "You did it: one person.", "you"),
    ("tu", "doer", "تُ", "I", "I did it.", "i"),
]

def examples(key, wanted, rows):
    """Four common words that show one kind of joined letter clearly. rows: (word id, lemma id, text, meaning, parts)"""
    best = {}
    for word_id, lemma, text, meaning, parts in rows:
        others = [p for p in parts if p[0] and p[0] != key and p[0] != "al"]
        if others or not any(p[0] == key for p in parts) or re.search("[(\\[,]", meaning): continue
        said = set(re.findall("[a-z]+", meaning.lower()))
        if not said & set(wanted.split()) or not 2 <= len(said) <= 4: continue
        best.setdefault(lemma, {}).setdefault((spelling(text), meaning), []).append(word_id)
    top = sorted(((len(ids), ids[0]) for forms in best.values() for ids in [max(forms.values(), key=len)]), key=lambda x: (-x[0], x[1]))
    return [i for _, i in top[:4]]
