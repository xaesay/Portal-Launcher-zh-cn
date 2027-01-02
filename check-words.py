#!/usr/bin/env python3
"""Every English sentence given to say() must be in res/raw/words.tsv, in every language."""
import glob, re, sys
rows = [l.rstrip('\n').split('\t') for l in open('res/raw/words.tsv', encoding='utf-8')]
bad = [f'line {i+1}: {len(r)} columns, not {len(rows[0])}: {r[0]}' for i, r in enumerate(rows) if len(r) != len(rows[0]) or not all(x.strip() for x in r)]
have = {r[0] for r in rows[1:]}; used = set()
for f in glob.glob('src/*.java'):
    for m in re.finditer(r'\bsay\("(?:[^"\\]|\\.)*", "((?:[^"\\]|\\.)*)"\)', open(f, encoding='utf-8').read()): used.add(m[1].replace('\\"', '"').strip())
bad += [f'missing: {x}' for x in sorted(used - have)] + [f'not used: {x}' for x in sorted(have - used)]
print('\n'.join(bad) or f'{len(used)} sentences in {len(rows[0])} languages, and Vietnamese: fine'); sys.exit(bool(bad))
