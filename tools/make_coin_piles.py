"""Draws the coin piles: one shared model of scattered coins, and a texture for each coin.  python3 tools/make_coin_piles.py"""
import json, math, os, random
from PIL import Image
OUT = os.path.dirname(os.path.dirname(os.path.abspath(__file__))) + '/src/main/resources/assets/splinterwood_questing/'
# rim, rim in shadow, face, face in shadow, crown
COINS = {'earthen_plains_copper': 'd98258 7a3a22 b4603d 8a4529 f2b08a', 'earthen_plains_silver': 'c8d0d9 59616d 98a2ae 757f8b f4f8fb',
         'earthen_plains_gold': 'f5cb58 8a5a12 d0972a a8741a fff0a0', 'earthen_plains_amber': 'fba63a 8c3406 e0701a b04a0a ffe08a'}
# the face, twice as fine as the model: o is the dark outline, so coins lying side by side stay apart
FACE = ['..oooooo..',
        '..RRRRRR..',
        'oRRFFFFRRo',
        'oRCFCCFCRo',
        'oRCCCCCCRo',
        'oRCCCCCCRo',
        'oRfrrrrfro',
        'oRRfffFrro',
        '..rrrrrr..',
        '..oooooo..']
for name, colors in COINS.items():
    R, r, F, f, C = [tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (255,) for c in colors.split()]
    o = tuple(int(v * .55) for v in r[:3]) + (255,); key = dict(R=R, r=r, F=F, f=f, C=C, o=o); im = Image.new('RGBA', (32, 32), F)
    for y, row in enumerate(FACE):
        for x, k in enumerate(row): im.putpixel((x, y), key.get(k, o))
    for x in range(10):                                             # the edge: ridges, and a dark line where the next coin begins
        im.putpixel((x, 12), R if x % 2 else F); im.putpixel((x, 13), o)
        im.putpixel((x, 14), F if x % 2 else f); im.putpixel((x, 15), o)
    im.save(OUT + f'textures/block/{name}_coin_pile.png')
    json.dump({'variants': {'': [{'model': f'splinterwood_questing:block/{name}_coin_pile', 'y': a} if a else {'model': f'splinterwood_questing:block/{name}_coin_pile'} for a in (0, 90, 180, 270)]}},
              open(OUT + f'blockstates/{name}_coin_pile.json', 'w'), indent=1)
    json.dump({'parent': 'splinterwood_questing:block/coin_pile', 'textures': {'0': f'splinterwood_questing:block/{name}_coin_pile'}}, open(OUT + f'models/block/{name}_coin_pile.json', 'w'), indent=1)
rnd = random.Random(12); parts = []; n = 0
def coin(x, y, z, turn, lean=None):
    """a round coin: a middle strip and two shorter sides"""
    global n
    y += n % 5 * 0.02; n += 1                                       # never two faces at exactly the same height
    for a, b, c, d in ((1, 0, 4, 5), (0, 1, 1, 4), (4, 1, 5, 4)):
        fr, to = [x - 2.5 + a, y, z - 2.5 + b], [x - 2.5 + c, y + 1, z - 2.5 + d]
        faces = {'up': {'uv': [a, b, c, d]}, 'down': {'uv': [a, b, c, d]}, 'north': {'uv': [a, 7, c, 8]}, 'south': {'uv': [a, 6, c, 7]}, 'west': {'uv': [b, 6, d, 7]}, 'east': {'uv': [b, 7, d, 8]}}
        for v in faces.values(): v['texture'] = '#0'
        e = {'from': [round(v, 3) for v in fr], 'to': [round(v, 3) for v in to], 'faces': faces}
        rot = lean or (('y', turn) if turn else None)
        if rot: e['rotation'] = {'angle': rot[1], 'axis': rot[0], 'origin': [round(x, 3), round(y + .5, 3), round(z, 3)]}
        parts.append(e)
# short stacks standing close together, the highest in the middle, then loose coins lying over them
STACKS = [(8, 8, 4)] + [(8 + math.cos(a) * 5, 8 + math.sin(a) * 5, h) for a, h in zip((.35, 1.4, 2.45, 3.5, 4.54, 5.59), (2, 3, 1, 3, 2, 1))]
for x, z, high in STACKS:
    for i in range(high): coin(x + rnd.uniform(-.3, .3) * (i > 0), i, z + rnd.uniform(-.3, .3) * (i > 0), 0)
coin(10.4, 3.05, 9.9, 0, ('x', -22.5)); coin(5.3, 2.5, 8.9, 0, ('z', 22.5)); coin(9.4, 2.6, 5.2, 0, ('x', 22.5)); coin(12.3, 1.3, 5.6, 0, ('z', -22.5)); coin(4.6, 1.3, 11.6, 0, ('x', -22.5))
coin(7.7, 4, 8.2, 45)
json.dump({'ambientocclusion': False, 'textures': {'particle': '#0'}, 'elements': parts}, open(OUT + 'models/block/coin_pile.json', 'w'))
lo = min(min(e['from'][0], e['from'][2]) for e in parts); hi = max(max(e['to'][0], e['to'][2]) for e in parts)
print(n, 'coins', len(parts), 'parts, from', lo, 'to', hi)
# the same model for Blockbench
import base64, uuid
ident = lambda t: str(uuid.uuid5(uuid.NAMESPACE_DNS, 'coinpile' + t))
png = base64.b64encode(open(OUT + 'textures/block/earthen_plains_gold_coin_pile.png', 'rb').read()).decode()
els = []
for i, e in enumerate(parts):
    rot = e.get('rotation'); r = [0, 0, 0]
    if rot: r['xyz'.index(rot['axis'])] = rot['angle']
    els.append({'name': f'coin {i // 3 + 1}', 'type': 'cube', 'uuid': ident(str(i)), 'from': e['from'], 'to': e['to'], 'rotation': r, 'origin': rot['origin'] if rot else [8, 0, 8], 'color': 0, 'autouv': 0,
                'faces': {k: {'uv': v['uv'], 'texture': 0} for k, v in e['faces'].items()}})
json.dump({'meta': {'format_version': '5.0', 'model_format': 'java_block', 'box_uv': False}, 'name': 'coin_pile', 'resolution': {'width': 16, 'height': 16}, 'elements': els, 'outliner': [e['uuid'] for e in els],
           'textures': [{'name': 'earthen_plains_gold_coin_pile.png', 'id': '0', 'uuid': ident('t'), 'width': 32, 'height': 32, 'uv_width': 16, 'uv_height': 16, 'internal': True, 'source': 'data:image/png;base64,' + png}]},
          open(os.path.dirname(OUT[:-1]).split('/src/')[0] + '/blockbench/coin_pile.bbmodel', 'w'))
