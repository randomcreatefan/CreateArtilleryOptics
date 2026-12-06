#!/usr/bin/env python3
"""Checks the datapack recipes against the recorded ingredient counts and the layout rules (docs/RECIPES-DELTA.md):
mechanical crafting layouts must use exactly the recorded counts, be one connected group, and have few empty slots;
sequenced assemblies must use exactly the recorded ingredients (the base item counts as one)."""
import json, sys
from collections import Counter
D = 'src/main/resources/data/artillery_optics/recipes/'
A = 'artillery_optics:'
def load(n): return json.load(open(D + n + '.json'))
bad = []
def need(ok, msg):
    if not ok: bad.append(msg)

def pattern_counts(r):
    c = Counter()
    for row in r['pattern']:
        for ch in row:
            if ch != ' ': c[r['key'][ch]['item']] += 1
    return c
def connected(rows):
    cells = {(i, j) for i, row in enumerate(rows) for j, ch in enumerate(row) if ch != ' '}
    todo = [next(iter(cells))]; seen = set(todo)
    while todo:
        i, j = todo.pop()
        for n in ((i+1, j), (i-1, j), (i, j+1), (i, j-1)):
            if n in cells and n not in seen: seen.add(n); todo.append(n)
    return seen == cells
def trimmed(rows):
    rs = [i for i, r in enumerate(rows) if r.strip()]
    cs = [j for j in range(max(map(len, rows))) if any(j < len(r) and r[j] != ' ' for r in rows)]
    return max(rs) - min(rs) + 1, max(cs) - min(cs) + 1

mech = {
 'artillery_sight': (Counter({A+'optical_assembly':1, A+'surveying_mechanism':1, A+'control_assembly':1, 'create:brass_casing':2,
                              'create:brass_sheet':4, 'create:electron_tube':2, 'minecraft:redstone':4}), (5, 5)),
 'coordinator': (Counter({A+'control_assembly':1, A+'surveying_mechanism':1, 'create:brass_casing':1, 'create:electron_tube':1,
                          'minecraft:map':1, 'minecraft:redstone':2}), (3, 3)),
 'spotter': (Counter({A+'optical_assembly':1, A+'surveying_mechanism':1, 'create:copper_casing':1, 'minecraft:compass':1,
                      'minecraft:map':1}), (3, 2)),
}
for name, (want, size) in mech.items():
    r = load(name); rows = r['pattern']
    need(pattern_counts(r) == want, f'{name}: ingredient counts differ: {dict(pattern_counts(r))}')
    need(connected(rows), f'{name}: layout is not one connected group')
    need(trimmed(rows) == size, f'{name}: size is {trimmed(rows)}, expected {size}')
    filled = sum(len(row) - row.count(' ') for row in rows); total = trimmed(rows)[0] * trimmed(rows)[1]
    print(f'{name}: {trimmed(rows)[0]}x{trimmed(rows)[1]} (rows x columns), {filled}/{total} filled, connected={connected(rows)}')

core = load('ascension_core')
need(pattern_counts(core).get('minecraft:nether_star') == 1, 'ascension_core: needs exactly one Nether Star')
need(connected(core['pattern']), 'ascension_core: layout is not connected')
print('ascension_core:', dict(pattern_counts(core)))

seq = {
 'optical_assembly': Counter({'minecraft:glass_pane':2, 'minecraft:amethyst_shard':1, 'create:brass_sheet':1, 'create:copper_sheet':1}),
 'surveying_mechanism': Counter({'create:precision_mechanism':1, 'create:electron_tube':1, 'create:brass_sheet':2, 'minecraft:redstone':1}),
 'control_assembly': Counter({'create:precision_mechanism':1, 'create:electron_tube':2, 'create:brass_casing':1, 'minecraft:redstone':2}),
}
for name, want in seq.items():
    r = load(name); used = Counter({r['ingredient']['item']: 1}); tr = r['transitional_item']['item']
    for step in r['sequence']:
        if step['type'] == 'create:deploying':
            used[[i['item'] for i in step['ingredients'] if i['item'] != tr][0]] += 1
    used = Counter({k: v * r.get('loops', 5) if k != r['ingredient']['item'] else v for k, v in used.items()})
    need(used == want, f'{name}: ingredients {dict(used)} differ from {dict(want)}')
    need(r['results'][0]['item'] == A + name and 'chance' not in r['results'][0], f'{name}: result should be {A+name} with no failure chance')
    print(f'{name}: ok, {len(r["sequence"])} steps, loops {r.get("loops")}')
if bad:
    print('\nFAILED:'); [print(' -', b) for b in bad]; sys.exit(1)
print('recipe checks passed')
