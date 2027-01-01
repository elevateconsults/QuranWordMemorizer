#!/usr/bin/env bash
# Downloads the sources listed in docs/DATA_SOURCES.md and rebuilds quran.db. Usage: tools/cloud/build_db.sh [output]
set -euo pipefail
cd "$(dirname "$0")/../.."
R=$PWD; W=${QURAN_BUILD:-$HOME/.quran-build}; D=$W/data; OUT=$(realpath -m "${1:-app/src/main/assets/quran.db}")
mkdir -p "$D/text" "$D/gloss"; cd "$D"
get() { [ -s "$1" ] || { curl -fsSL -o "$1.part" "$2"; mv "$1.part" "$1"; }; }
get text.tgz https://registry.npmjs.org/@quran.ws/text/-/text-1.0.0.tgz
get gloss.tgz https://registry.npmjs.org/@kmaslesa/holy-quran-word-by-word-full-data/-/holy-quran-word-by-word-full-data-1.0.6.tgz
tar xzf text.tgz -C text; tar xzf gloss.tgz -C gloss
H=https://huggingface.co/datasets/quranlab/quran/resolve/main
get morphology-ar.parquet $H/morphology-ar/train-00000-of-00001.parquet
get en-pickthall.parquet $H/en-pickthall/train-00000-of-00001.parquet
get rowwad.csv https://quranenc.com/downloads/csv/english_rwwad_v1.0.22-csv.1.csv
get itani.zip https://d.clearquran.com/text/clearquran-txt-allah-edition.zip
python3 -c "import zipfile; open(\"itani.txt\",\"wb\").write(zipfile.ZipFile(\"itani.zip\").read(\"clearquran-allah-edition.txt\"))"
"$W/py/bin/python" "$R/tools/build_quran_db.py" --text text/package/data/hafs.json --gloss gloss/package/data.json \
  --morphology morphology-ar.parquet --names en-pickthall.parquet --rowwad rowwad.csv --itani itani.txt \
  --core "$R/tools/core_words.tsv" --more "$R/tools/more_words.tsv" --out "$OUT"
