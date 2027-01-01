#!/usr/bin/env python3
"""Builds app/src/main/assets/quran.db, the read-only Quran content database.

Inputs (pass their paths; see docs/DATA_SOURCES.md for where each comes from):
  --text        hafs.json       from npm @quran.ws/text 1.0.0
  --gloss       data.json       from npm @kmaslesa/holy-quran-word-by-word-full-data 1.0.6
  --morphology  morphology-ar parquet, --names en-pickthall parquet (used only for the English surah names)
                                from Hugging Face quranlab/quran
  --rowwad      english_rwwad csv from quranenc.com, --itani clearquran-allah-edition.txt from clearquran.com
  --core        tools/core_words.tsv, the meanings written for this app
  --more        tools/more_words.tsv, more of them, for words outside the core list
Requires pyarrow. Any verse that does not line up word for word stops the build.
"""
import argparse, bisect, collections, csv, io, json, os, re, sqlite3, unicodedata
import pyarrow.parquet as pq
import word_parts

# Verses where the printed text and the meanings split words differently.
# Each list maps a printed word to the source word position(s) it corresponds to.
SPLITS = {
    (2, 181): [[1], [2], [3], [3], [4], [5], [6], [7], [8], [9], [10], [11], [12], [13]],
    (8, 6): [[1], [2], [3], [4], [4], [5], [6], [7], [8], [9], [10], [11]],
    (13, 37): [[1], [2], [3], [4], [5], [6], [7], [8], [8]] + [[i] for i in range(9, 20)],
    (15, 7): [[1, 2], [3], [4], [5], [6], [7], [8]],
    (37, 130): [[1], [2], [3], [3]],
}

def plain(s):
    return "".join(c for c in unicodedata.normalize("NFD", s) if not unicodedata.combining(c)) \
        .replace("‘", "'").replace("’", "'").replace("ʿ", "'").replace("ʾ", "'")

def bare_meaning(g):
    s = re.sub(r"\([^)]*\)|\[[^\]]*\]", " ", g)
    s = re.sub(r"\s+", " ", s).strip(" ,.;:-")
    return s or re.sub(r"[()\[\]]", "", g).strip()

def read_rowwad(path):
    """The wording and its footnotes, both kept whole as QuranEnc's terms require."""
    text = open(path, encoding="utf-8-sig").read()
    rows = csv.DictReader(io.StringIO(text[text.index("id,sura,aya,"):]))
    return {(int(r["sura"]), int(r["aya"])): (r["translation"].strip(),
            "\n".join(x.strip() for x in r["footnotes"].strip().splitlines())) for r in rows}

def read_itani(path):
    lines = (l.split("|", 2) for l in open(path, encoding="utf-8-sig") if re.match(r"\d+\|\d+\|", l))
    return {(int(s), int(n)): text.strip() for s, n, text in lines}

ALEFS = re.compile("[\u0627\u0623\u0625\u0622\u0671\u0621\u0624\u0626]")

def search_key(text):
    """One spelling for the Quran's script and everyday Arabic. SearchKey.kt must do exactly the same."""
    s = unicodedata.normalize("NFKC", text)
    s = re.sub("\u0648\u0670", "", s)                       # waw standing for a long a, as in salah
    s = re.sub("\u0649\u0670(?=[\u0621-\u064a\u0671])", "", s)  # the same with ya, inside a word
    s = "".join(c for c in s if "\u0621" <= c <= "\u063a" or "\u0641" <= c <= "\u064a" or c == "\u0671")
    s = ALEFS.sub("", s).replace("\u0649", "\u064a").replace("\u0629", "\u0647")
    return re.sub("([\u0644\u0648\u064a])\\1", r"\1", s)

def main():
    ap = argparse.ArgumentParser()
    for a in ("text", "gloss", "morphology", "names", "rowwad", "itani", "core", "more", "out"):
        ap.add_argument("--" + a, required=True)
    a = ap.parse_args()

    h = json.load(open(a.text, encoding="utf-8"))
    gloss = collections.defaultdict(dict)
    for page in json.load(open(a.gloss, encoding="utf-8")):
        for line in page["ayahs"]:
            for w in line["words"]:
                if w["char_type_name"] == "word":
                    key = tuple(map(int, w["parentAyahVerseKey"].split(":")))
                    gloss[key][w["position"]] = (w["translation"]["text"].strip(),
                                                 (w["transliteration"]["text"] or "").strip())
    morph = collections.defaultdict(lambda: collections.defaultdict(list))
    for r in pq.read_table(a.morphology).to_pylist():
        morph[(r["surah"], r["ayah"])][r["word_index"]].append(r)
    trans = {(r["surah"], r["ayah"]): r for r in pq.read_table(a.names).to_pylist()}

    rowwad, itani = read_rowwad(a.rowwad), read_itani(a.itani)
    if not (set(rowwad) == set(itani) == set(trans)): raise SystemExit("a translation has missing or extra verses")

    words, n = h["words"], len(h["words"])
    before, after = collections.defaultdict(str), collections.defaultdict(str)
    for pos, kind in h["marks"]:
        m = h["mark_types"][kind]
        if m["side"] == "before": before[pos] += m["sign"] + " "
        else: after[pos] += m["sign"]

    if os.path.exists(a.out): os.remove(a.out)
    db = sqlite3.connect(a.out)
    db.executescript("""
      PRAGMA page_size=4096;
      CREATE TABLE `surah` (`id` INTEGER NOT NULL, `name_ar` TEXT NOT NULL, `name_en` TEXT NOT NULL,
        `meaning` TEXT NOT NULL, `revelation` TEXT NOT NULL, `ayah_count` INTEGER NOT NULL,
        `start_page` INTEGER NOT NULL, `has_basmalah` INTEGER NOT NULL, PRIMARY KEY(`id`));
      CREATE TABLE `ayah` (`id` INTEGER NOT NULL, `surah` INTEGER NOT NULL, `number` INTEGER NOT NULL,
        `page` INTEGER NOT NULL, `juz` INTEGER NOT NULL, `rowwad` TEXT NOT NULL,
        `rowwad_notes` TEXT NOT NULL, `itani` TEXT NOT NULL,
        `word_count` INTEGER NOT NULL, PRIMARY KEY(`id`));
      CREATE TABLE `lemma` (`id` INTEGER NOT NULL, `text` TEXT NOT NULL, `root` TEXT NOT NULL,
        `meaning` TEXT NOT NULL, `frequency` INTEGER NOT NULL, PRIMARY KEY(`id`));
      CREATE TABLE `word` (`id` INTEGER NOT NULL, `surah` INTEGER NOT NULL, `ayah` INTEGER NOT NULL,
        `position` INTEGER NOT NULL, `text` TEXT NOT NULL, `before_mark` TEXT NOT NULL, `after_mark` TEXT NOT NULL,
        `meaning` TEXT NOT NULL, `transliteration` TEXT NOT NULL, `lemma_id` INTEGER NOT NULL,
        `page` INTEGER NOT NULL, `line` INTEGER NOT NULL, `source_position` INTEGER NOT NULL,
        `form_id` INTEGER NOT NULL, `plain` INTEGER NOT NULL, `parts` TEXT NOT NULL, PRIMARY KEY(`id`));
      CREATE TABLE `joined` (`id` INTEGER NOT NULL, `letters_key` TEXT NOT NULL, `place` TEXT NOT NULL, `arabic` TEXT NOT NULL,
        `meaning` TEXT NOT NULL, `note` TEXT NOT NULL, `examples` TEXT NOT NULL, PRIMARY KEY(`id`));
      CREATE TABLE `search_form` (`search_key` TEXT NOT NULL, `lemma_id` INTEGER NOT NULL, `word_id` INTEGER NOT NULL,
        `count` INTEGER NOT NULL, PRIMARY KEY(`search_key`, `lemma_id`));
    """)

    starts = h["ayah_starts"]; ends = starts[1:] + [n]
    surah_starts = set(h["surah_starts"])
    unit = lambda layer, pos: bisect.bisect_right(h[layer], pos)
    rows, ayahs, lemma_key_rows = [], [], []
    s = num = 0
    for gid, (b, e) in enumerate(zip(starts, ends), 1):
        if b in surah_starts: s, num = s + 1, 0
        num += 1
        key = (s, num)
        mapping = SPLITS.get(key) or [[i] for i in range(1, e - b + 1)]
        used = {i for m in mapping for i in m}
        for name, src in (("gloss", gloss), ("morphology", morph)):
            if set(src[key]) != used or len(mapping) != e - b:
                raise SystemExit(f"{name} does not line up at {key}: {len(src[key])} vs {e - b}")
        ayahs.append((gid, s, num, unit("page_starts", b), unit("juz_starts", b), *rowwad[key], itani[key], e - b))
        for i, src in enumerate(mapping):
            pos = b + i
            g = " ".join(gloss[key][p][0] for p in src)
            t = " ".join(gloss[key][p][1] for p in src).strip()
            if not g: raise SystemExit(f"no meaning at {key}:{i + 1}")
            segs = [x for p in src for x in morph[key][p] if x["seg_type"] == "STEM"]
            stem = next((x for x in segs if x["root"] and x["lemma"]), None) or next((x for x in segs if x["lemma"]), None)
            lk = (stem["lemma"], stem["root"] or "") if stem else ("", h["rasm_imlai"][pos] or plain(words[pos]))
            parts = word_parts.split(words[pos], [x for p in src for x in morph[key][p]], g)
            inside = next((p for p in parts if not p[0]), None)
            lemma_key_rows.append((lk, words[pos], inside[3] or g if inside else g))
            rows.append([s * 1000000 + num * 1000 + i + 1, s, num, i + 1, words[pos], before[pos], after[pos],
                         g, t, lk, unit("page_starts", pos), unit("line_starts", pos), src[0], parts])

    groups = collections.defaultdict(list)
    for lk, form, g in lemma_key_rows: groups[lk].append((form, g))
    ids = {}
    for i, (lk, items) in enumerate(sorted(groups.items(), key=lambda kv: (-len(kv[1]), kv[0])), 1):
        ids[lk] = i
        meaning = collections.Counter(bare_meaning(g) for _, g in items).most_common(1)[0][0]
        text, root = (lk[0], " ".join(lk[1])) if lk[0] else (items[0][0], "")
        db.execute("INSERT INTO lemma VALUES (?,?,?,?,?)", (i, text, root, meaning, len(items)))
    core = [l.rstrip("\n").split("\t") for l in open(a.core, encoding="utf-8") if not l.startswith("#")]
    for rank, corpus_text, shown, meaning in core:
        if db.execute("SELECT text FROM lemma WHERE id = ?", (rank,)).fetchone()[0] != corpus_text:
            raise SystemExit(f"core word {rank} is not {corpus_text}")
        db.execute("UPDATE lemma SET text = ?, meaning = ? WHERE id = ?", (shown or corpus_text, meaning, rank))
    by_name = {(t, r): (i, m) for i, t, r, m in db.execute("SELECT id, text, root, meaning FROM lemma")}
    for line in open(a.more, encoding="utf-8"):
        if line.startswith("#"): continue
        corpus_text, root, meaning = line.rstrip("\n").split("\t")
        if (corpus_text, root) not in by_name: raise SystemExit(f"no base word {corpus_text} {root}")
        db.execute("UPDATE lemma SET meaning = ? WHERE id = ?", (meaning, by_name[corpus_text, root][0]))
    for r in rows: r[9] = ids[r[9]]
    # The same spelling of the same base word is one thing to learn, wherever it appears.
    base = {i: (t, m) for i, t, m in db.execute("SELECT id, text, meaning FROM lemma")}
    form_ids = {}
    for r in rows:
        parts = r.pop()
        inside = next((p for p in parts if not p[0]), None)
        plain_word = all(p[0] in ("", "al") for p in parts) and \
            word_parts.shape(inside[2] if inside else r[4]) == word_parts.shape(base[r[9]][0])
        for p in parts:
            if p[3] is None: p[3] = base[r[9]][1]
        r += [form_ids.setdefault((r[9], word_parts.spelling(r[4])), r[0]), int(plain_word),
              "\n".join("\t".join(map(str, p)) for p in parts)]
    split_rows = [(r[0], r[9], r[4], r[7], [p.split("\t") for p in r[15].split("\n")]) for r in rows if r[15]]
    for i, (key, place, arabic, meaning, note, wanted) in enumerate(word_parts.LESSON, 1):
        found = word_parts.examples(key, wanted, split_rows)
        if len(found) < 3: raise SystemExit(f"too few examples of {key}: {found}")
        db.execute("INSERT INTO joined VALUES (?,?,?,?,?,?,?)", (i, key, place, arabic, meaning, note, ",".join(map(str, found))))
    forms = collections.defaultdict(list)
    for r in rows: forms[(search_key(r[4]), r[9])].append(r[0])
    for lemma_id, text in db.execute("SELECT id, text FROM lemma").fetchall():
        key = (search_key(text), lemma_id)
        if key not in forms: forms[key].append(None)
    first = {}
    for r in rows: first.setdefault(r[9], r[0])
    db.executemany("INSERT INTO search_form VALUES (?,?,?,?)",
                   [(k, l, v[0] or first[l], len(v)) for (k, l), v in forms.items() if k])
    db.executemany("INSERT INTO word VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", rows)
    db.executemany("INSERT INTO ayah VALUES (?,?,?,?,?,?,?,?,?)", ayahs)
    for x in h["surahs"]:
        t = trans[(x["number"], 1)]
        db.execute("INSERT INTO surah VALUES (?,?,?,?,?,?,?,?)",
                   (x["number"], x["name_ar"], plain(x["name_en"]), t["surah_name_en_translation"],
                    "Makkah" if x["revelation"] == "makki" else "Madinah", x["ayah_count"],
                    ayahs[x["first_ayah"]][3], int(x["has_basmalah"])))
    db.executescript("""
      CREATE INDEX `index_ayah_surah_number` ON `ayah` (`surah`, `number`);
      CREATE INDEX `index_ayah_page` ON `ayah` (`page`);
      CREATE INDEX `index_word_surah_ayah` ON `word` (`surah`, `ayah`);
      CREATE INDEX `index_word_page` ON `word` (`page`);
      CREATE INDEX `index_word_lemma_id` ON `word` (`lemma_id`);
      CREATE INDEX `index_lemma_root` ON `lemma` (`root`);
      PRAGMA user_version=4;
    """)
    db.commit(); db.execute("VACUUM")
    q = lambda sql: db.execute(sql).fetchone()[0]
    assert q("SELECT COUNT(*) FROM surah") == 114 and q("SELECT COUNT(*) FROM ayah") == 6236
    assert q("SELECT COUNT(*) FROM ayah WHERE rowwad = '' OR itani = ''") == 0
    assert q("SELECT COUNT(DISTINCT page) FROM word") == 604 and q("SELECT COUNT(*) FROM word") == n
    print("words", n, "base words", len(ids), "bytes", os.path.getsize(a.out))

if __name__ == "__main__":
    main()
