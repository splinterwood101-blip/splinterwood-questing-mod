"""Draws the job board and the sealed package.  python3 tools/make_job_board.py"""
import json, random
from PIL import Image
A = 'src/main/resources/assets/splinterwood_questing/'
h = lambda c: tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (255,)
im = Image.new('RGBA', (32, 32)); px = im.putpixel
for y in range(32):
    for x in range(32):
        edge = min(x, y, 31 - x, 31 - y)
        plank = y // 7
        px((x, y), h('3b2817') if edge == 0 else h('6b4a2b') if edge == 1 else h('5a3d22') if edge == 2 else h('8a6238') if y % 7 == 2 else h('b08550') if plank % 2 else h('a67c49'))
# papers: where, size, color, seal
for x, y, w, t, paper, seal in ((4, 4, 8, 10, 'ece0bd', 'a8261e'), (14, 5, 7, 8, 'f5ecd2', '3f6fae'), (23, 4, 6, 11, 'e3d3a6', 'c79a4b'), (5, 17, 10, 9, 'f5ecd2', 'c79a4b'), (18, 16, 9, 11, 'ece0bd', 'a8261e')):
    for j in range(t):
        for i in range(w):
            px((x + i, y + j), h('c9b98c') if j == t - 1 or i == w - 1 else h(paper))
    for j in range(3, t - 2, 2):
        for i in range(1, w - 2 - (j % 4 == 1)): px((x + i, y + j), h('8d7c57'))
    for i in (0, 1): px((x + w // 2 - 1 + i, y + 1), h(seal)); px((x + w // 2 - 1 + i, y), h(seal))
im.save(A + 'textures/block/job_board.png')
f = lambda *uv: {'uv': list(uv), 'texture': '#0'}
side = {'north': f(0, 0, 16, 1), 'south': f(0, 0, 16, 1), 'up': f(0, 0, 16, 1), 'down': f(0, 0, 16, 1), 'east': f(0, 0, 1, 16), 'west': f(0, 0, 1, 16)}
def bar(a, b, uv): return {'from': a, 'to': b, 'faces': {k: f(*uv) for k in side}}
parts = [{'from': [1, 1, 15], 'to': [15, 15, 16], 'faces': {'north': f(1, 1, 15, 15), 'south': f(0, 0, 1, 1)}},
         bar([0, 15, 14], [16, 16, 16], (0, 0.5, 16, 1.5)), bar([0, 0, 14], [16, 1, 16], (0, 0.5, 16, 1.5)), bar([0, 1, 14], [1, 15, 16], (0.5, 1, 1.5, 15)), bar([15, 1, 14], [16, 15, 16], (0.5, 1, 1.5, 15))]
json.dump({'parent': 'block/block', 'textures': {'0': 'splinterwood_questing:block/job_board', 'particle': '#0'}, 'elements': parts,
           'display': {'gui': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [.95, .95, .95]}}}, open(A + 'models/block/job_board.json', 'w'), indent=1)
json.dump({'variants': {f'facing={d}': {'model': 'splinterwood_questing:block/job_board', **({'y': r} if r else {})} for d, r in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}}, open(A + 'blockstates/job_board.json', 'w'), indent=1)
json.dump({'parent': 'splinterwood_questing:block/job_board'}, open(A + 'models/item/job_board.json', 'w'))
P = ['................', '................', '..oooooooooooo..', '.oLLLLLsSLLLLLo.', '.oPPPPPsSPPPPPo.', '.oPPPPPsSPPPPPo.', '.oPPPPPsSPPPPPo.', '.ossssrRRrsssso.', '.oSSSSrWRrSSSSo.', '.oPPPPrrrrPPPPo.', '.oPPPPPsSPPPPPo.', '.oPPPPPsSPPPPPo.', '.oDDDDDsSDDDDDo.', '..oooooooooooo..', '................', '................']
C = dict(o='4a3018', L='dcb983', P='c69a5e', D='a87d45', s='8d8266', S='6f6650', r='7d1712', R='b9281f', W='e86a5c')
im = Image.new('RGBA', (16, 16))
for y, row in enumerate(P):
    for x, k in enumerate(row):
        if k in C: im.putpixel((x, y), h(C[k]))
im.save(A + 'textures/item/package.png')
json.dump({'parent': 'item/generated', 'textures': {'layer0': 'splinterwood_questing:item/package'}}, open(A + 'models/item/package.json', 'w'))
