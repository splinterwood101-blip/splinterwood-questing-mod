"""Draws the coin piles: one shared model of scattered coins, and a texture for each coin.  python3 tools/make_coin_piles.py"""
import json, math, os, random
from PIL import Image
OUT = os.path.dirname(os.path.dirname(os.path.abspath(__file__))) + '/src/main/resources/assets/splinterwood_questing/'
# rim, rim in shadow, face, face in shadow, crown
COINS = {'earthen_plains_copper': 'd98258 7a3a22 b4603d 8a4529 f2b08a', 'earthen_plains_silver': 'c8d0d9 59616d 98a2ae 757f8b f4f8fb',
         'earthen_plains_gold': 'f5cb58 8a5a12 d0972a a8741a fff0a0', 'earthen_plains_amber': 'fba63a 8c3406 e0701a b04a0a ffe08a'}
FACE = ['.RRR.', 'RCFCR', 'RCCCr', 'RfffR', '.rrr.']
for name, colors in COINS.items():
    R, r, F, f, C = [tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (255,) for c in colors.split()]
    key = dict(R=R, r=r, F=F, f=f, C=C); im = Image.new('RGBA', (16, 16), F)
    for y, row in enumerate(FACE):
        for x, k in enumerate(row): im.putpixel((x, y), key.get(k, r))
    for x in range(5): im.putpixel((x, 6), (R, f, F, f, r)[x])      # the edge, lit side
    for x in range(5): im.putpixel((x, 7), (F, r, f, r, r)[x])      # the edge, dark side
    im.save(OUT + f'textures/block/{name}_coin_pile.png')
    json.dump({'variants': {'': [{'model': f'splinterwood_questing:block/{name}_coin_pile', 'y': a} if a else {'model': f'splinterwood_questing:block/{name}_coin_pile'} for a in (0, 90, 180, 270)]}},
              open(OUT + f'blockstates/{name}_coin_pile.json', 'w'), indent=1)
    json.dump({'parent': 'splinterwood_questing:block/coin_pile', 'textures': {'0': f'splinterwood_questing:block/{name}_coin_pile'}}, open(OUT + f'models/block/{name}_coin_pile.json', 'w'), indent=1)
rnd = random.Random(12); parts = []; n = 0
def coin(x, y, z, turn, lean=None):
    """a round coin: a middle strip and two shorter sides"""
    global n
    y += n % 7 * 0.035; n += 1                                       # never two faces at exactly the same height
    for a, b, c, d in ((1, 0, 4, 5), (0, 1, 1, 4), (4, 1, 5, 4)):
        fr, to = [x - 2.5 + a, y, z - 2.5 + b], [x - 2.5 + c, y + 1, z - 2.5 + d]
        faces = {'up': {'uv': [a, b, c, d]}, 'down': {'uv': [a, b, c, d]}, 'north': {'uv': [a, 7, c, 8]}, 'south': {'uv': [a, 6, c, 7]}, 'west': {'uv': [b, 6, d, 7]}, 'east': {'uv': [b, 7, d, 8]}}
        for v in faces.values(): v['texture'] = '#0'
        e = {'from': [round(v, 3) for v in fr], 'to': [round(v, 3) for v in to], 'faces': faces}
        rot = lean or (('y', turn) if turn else None)
        if rot: e['rotation'] = {'angle': rot[1], 'axis': rot[0], 'origin': [round(x, 3), round(y + .5, 3), round(z, 3)]}
        parts.append(e)
for y, count, radius in ((0, 11, 5.1), (0, 4, 1.9), (1, 8, 3.7), (1, 2, 1.0), (2, 5, 2.4), (3, 3, 1.3), (4, 1, 0.3)):
    start = rnd.random() * 6.3
    for i in range(count):
        a = start + math.tau * i / count + rnd.uniform(-.12, .12); r = radius + rnd.uniform(-.35, .3)
        coin(8 + math.cos(a) * r, y, 8 + math.sin(a) * r, rnd.choice((-45, -22.5, 0, 22.5, 45)))
coin(12.2, 1.1, 10.6, 0, ('z', -22.5)); coin(4.2, 1.2, 5.6, 0, ('z', 22.5)); coin(9.6, 2.2, 3.9, 0, ('x', -22.5)); coin(6.4, 2.1, 12, 0, ('x', 22.5))
json.dump({'ambientocclusion': False, 'textures': {'particle': '#0'}, 'elements': parts}, open(OUT + 'models/block/coin_pile.json', 'w'))
lo = min(min(e['from'][0], e['from'][2]) for e in parts); hi = max(max(e['to'][0], e['to'][2]) for e in parts)
print(n, 'coins', len(parts), 'parts, from', lo, 'to', hi)
