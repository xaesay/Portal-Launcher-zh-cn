#!/bin/bash
# Downloads the sources used by gen_dict.py into tools/data (not committed).
# Sources and licenses: see ../THIRD_PARTY_NOTICES.md
set -e
cd "$(dirname "$0")"
mkdir -p data && cd data
curl -sL -m 180 -o pinyin.txt https://raw.githubusercontent.com/mozillazg/pinyin-data/master/pinyin.txt
curl -sL -m 180 -o jieba_dict.txt https://raw.githubusercontent.com/fxsjy/jieba/master/jieba/dict.txt
curl -sL -m 180 -o cedict.gz "https://www.mdbg.net/chinese/export/cedict/cedict_1_0_ts_utf-8_mdbg.txt.gz"
gzip -t cedict.gz
ls -la
