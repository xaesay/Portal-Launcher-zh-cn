# -*- coding: utf-8 -*-
# Part of the Simplified Chinese fork of Portal Launcher (GPL-3.0, see ../LICENSE).
# Copyright (C) 2027 秀一同学 - https://github.com/xaesay/Portal-Launcher-zh-cn
# Data sources and their licenses: see ../THIRD_PARTY_NOTICES.md
"""Build a compact pinyin -> candidates table for Portal Keyboard.
Sources: mozillazg/pinyin-data (char readings), CC-CEDICT (phrase pinyin), jieba dict (frequencies)."""
import gzip, re, sys, unicodedata, collections, os

BASE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(BASE)   # repository root
DATA = os.path.join(BASE, "data")

def norm_syllable(s):
    s = s.strip().lower()
    s = s.replace("u:", "v").replace("ü", "v")
    # strip tone marks / diacritics
    out = []
    for ch in s:
        if ch in "abcdefghijklmnopqrstuvwxyz":
            out.append(ch)
        elif ch in "üǖǘǚǜ":
            out.append("v")
        else:
            d = unicodedata.normalize("NFD", ch)
            base_ = "".join(c for c in d if unicodedata.category(c) != "Mn")
            base_ = base_.replace("ü", "v").replace("u:", "v")
            if len(base_) == 1 and base_ in "abcdefghijklmnopqrstuvwxyz":
                out.append(base_)
    return "".join(out)

# ---- 1. pinyin-data: char -> readings
readings = collections.defaultdict(list)   # char -> [syllable]
char_reading = {}
syl_chars = collections.defaultdict(set)
re_line = re.compile(r"^U\+([0-9A-Fa-f]+):\s*([^#]+)")
with open(os.path.join(DATA, "pinyin.txt"), encoding="utf-8") as f:
    for line in f:
        if not line.startswith("U+"):
            continue
        m = re_line.match(line)
        if not m:
            continue
        cp = int(m.group(1), 16)
        ch = chr(cp)
        if not ("\u4e00" <= ch <= "\u9fff" or "\u3400" <= ch <= "\u4dbf"):
            continue
        pys = [norm_syllable(x) for x in m.group(2).split(",")]
        pys = [p for p in pys if 1 <= len(p) <= 6 and p.isalpha()]
        if not pys:
            continue
        readings[ch] = pys
        for p in pys:
            syl_chars[p].add(ch)

# ---- 2. jieba frequencies
char_freq = {}
word_freq = {}
with open(os.path.join(DATA, "jieba_dict.txt"), encoding="utf-8") as f:
    for line in f:
        parts = line.split()
        if len(parts) < 2:
            continue
        w, fr = parts[0], int(parts[1])
        if len(w) == 1:
            char_freq[w] = max(char_freq.get(w, 0), fr)
        else:
            word_freq[w] = max(word_freq.get(w, 0), fr)

# ---- 3. cedict: simplified word -> set of pinyin keys
cedict = collections.defaultdict(set)   # word -> {key}
re_ced = re.compile(r"^(\S+)\s+(\S+)\s+\[([^\]]+)\]")
is_cjk = lambda s: all("\u4e00" <= c <= "\u9fff" for c in s)
with gzip.open(os.path.join(DATA, "cedict.gz"), "rt", encoding="utf-8") as f:
    for line in f:
        if line.startswith("#"):
            continue
        m = re_ced.match(line)
        if not m:
            continue
        simp = m.group(2)
        if not (2 <= len(simp) <= 6 and is_cjk(simp)):
            continue
        toks = m.group(3).split()
        key = "".join(norm_syllable(t) for t in toks)
        if not key or not key.isalpha() or len(key) > 24:
            continue
        if any(not (1 <= len(norm_syllable(t)) <= 6) for t in toks):
            continue
        cedict[simp].add(key)

# ---- 4. build dict
dict_lists = collections.defaultdict(list)   # key -> list of (score, kind, cand)
# chars per syllable
for syl, chars in syl_chars.items():
    # a char gets its full frequency only under its first (most common) reading
    score = {c: (char_freq.get(c, 0) if readings.get(c) and readings[c][0] == syl else 0) for c in chars}
    ordered = sorted(chars, key=lambda c: (-score[c], ord(c)))
    dict_lists[syl].extend((score[c], 0, c) for c in ordered[:48])

# phrases
min_freq = int(sys.argv[1]) if len(sys.argv) > 1 else 10
max_word_len = int(sys.argv[2]) if len(sys.argv) > 2 else 6
phrase_count = 0
for w, fr in word_freq.items():
    if fr < min_freq or not (2 <= len(w) <= max_word_len) or not is_cjk(w):
        continue
    keys = cedict.get(w)
    if not keys:
        continue
    phrase_count += 1
    for k in keys:
        dict_lists[k].append((fr, 1, w))

# ---- 5. finalize ordering & cap
out = {}
for k, lst in dict_lists.items():
    # words first unless key is itself a syllable (then chars first)
    is_syl = k in syl_chars
    lst.sort(key=lambda x: (x[1] if is_syl else 1 - x[1], -x[0]))
    # dedup
    seen = set()
    res = []
    for _, _, c in lst:
        if c in seen:
            continue
        seen.add(c)
        res.append(c)
        if len(res) >= 48:
            break
    out[k] = res

if __name__ == "__main__":
    outpath = os.path.join(ROOT, "res", "raw", "pinyin.dat")
    if len(sys.argv) > 3:
        outpath = sys.argv[3]
    os.makedirs(os.path.dirname(outpath), exist_ok=True)
    with open(outpath, "w", encoding="utf-8", newline="\n") as f:
        f.write("#pinyin-dict-v1\n")
        for k in sorted(out):
            f.write(k + "|" + " ".join(out[k]) + "\n")
    size = os.path.getsize(outpath)
    print(f"syllables={len(syl_chars)} phrases_in_dict={phrase_count} keys={len(out)} bytes={size}")
    # samples
    for k in ["ni", "hao", "nihao", "xian", "fangan", "zhongguo", "women", "shenme", "lv", "se", "a", "shi", "de", "le", "zai", "bu"]:
        print(k, "->", " ".join(out.get(k, [])[:12]))
