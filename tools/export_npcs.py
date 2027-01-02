"""Turns the NPC models in blockbench/ into game files. Run from the project folder: python3 tools/export_npcs.py

Guild members (standard player skin layout): a body picture, and a gray hair picture that the game colors in.
Named people (Hilda, the bar keeper, Golly, the guild master): shape and animations in npc/(name).json, one picture for each texture."""
import base64, io, json, pathlib
from collections import Counter
import numpy as np
from PIL import Image

ASSETS = pathlib.Path('src/main/resources/assets/splinterwood_questing')
OUT = ASSETS / 'textures/entity/npc'
MAIN = 224  # how bright the main hair color is drawn; lighter streaks go up to 255


def load(name):
    m = json.load(open(f'blockbench/{name}.bbmodel'))
    return m, [np.asarray(Image.open(io.BytesIO(base64.b64decode(t['source'].split(',')[1]))).convert('RGBA')).copy() for t in m['textures']]


def member(name):
    a = load(f'guild_member_{name}')[1][0]
    on = a[..., 3] > 0
    top = a[0:8, 8:16][on[0:8, 8:16]][:, :3]  # the top of the head is all hair
    main = np.array(Counter(map(tuple, top.tolist())).most_common(1)[0][0], float)
    skin = np.array(Counter(tuple(c) for c in a[20 + 8:32, 44:48, :3].reshape(-1, 3).tolist()).most_common(1)[0][0])
    where = np.zeros(on.shape, bool)
    where[0:16] = True            # head and its outer layer
    where[16:48, 16:40] = True    # hair hanging down the body
    c = a[..., :3].astype(float)
    # the same hue as the main hair color, lighter or darker
    unit = lambda v: v / np.maximum(np.linalg.norm(v, axis=-1, keepdims=True), 1)
    hair = on & where & ((unit(c) * unit(main)).sum(-1) > .995) & (c.sum(-1) > main.sum() * .6) & (c.sum(-1) < main.sum() * 1.5)
    h = np.zeros_like(a)
    h[hair, :3] = np.clip(c[hair].sum(-1, keepdims=True) / main.sum() * MAIN, 0, 255).round()
    h[hair, 3] = 255
    body = a.copy()
    under = np.zeros(on.shape, bool); under[0:16, 0:32] = True
    body[hair & under, :3] = skin
    shirt = np.array(Counter(tuple(x) for x in a[20:26, 32:40, :3].reshape(-1, 3).tolist()).most_common(1)[0][0])
    plain = np.zeros(on.shape, bool); plain[16:32, 16:40] = True
    body[hair & plain, :3] = shirt
    body[hair & ~under & ~plain] = 0
    Image.fromarray(body).save(OUT / f'guild_member_{name}.png')
    Image.fromarray(h).save(OUT / f'guild_member_{name}_hair.png')
    print(name, 'hair', '%02x%02x%02x' % tuple(int(v) for v in main), int(hair.sum()), 'pixels')


def person(name, textures):
    m, T = load(name)
    for file, i in textures.items():
        Image.fromarray(T[i]).save(OUT / f'{file}.png')
    cubes = {e['uuid']: e for e in m['elements']}
    groups = {g['uuid']: g for g in m['groups']}
    parts, names = {}, {}
    key = lambda s: s.lower().replace(' ', '_')

    def walk(node, parent, origin):
        if isinstance(node, str):
            e = cubes[node]
            f, t, o = e['from'], e['to'], e['origin']
            grow = e.get('inflate', 0)
            if 'Leg Layer' in e['name']: grow = min(grow, .2)  # so the coat tails don't flicker against the belt
            i = m['textures'][0]
            box = lambda p: {'at': [round(p[0] - t[0], 3), round(t_y(p, t), 3), round(f[2] - p[2], 3)], 'size': [t[n] - f[n] for n in range(3)], 'uv': e.get('uv_offset', [0, 0]), 'grow': grow}
            t_y = lambda p, t: p[1] - t[1]
            if not T[0][e.get('uv_offset', [0, 0])[1]:, :, 3].any(): return
            if 'Hat' in e['name'] and e.get('visibility') is False: return
            turn = e.get('rotation', [0, 0, 0])
            if any(turn):
                parts[key(e['name']) + '_' + str(len(parts))] = {'parent': parent, 'pivot': [origin[0] - o[0], origin[1] - o[1], o[2] - origin[2]], 'turn': [-turn[0], -turn[1], turn[2]], 'cubes': [box(o)]}
            else:
                parts[parent]['cubes'].append(box(origin))
            return
        g = groups[node['uuid']]
        n, o = key(g['name']), g['origin']
        names[node['uuid']] = n
        parts[n] = {'parent': parent, 'pivot': [origin[0] - o[0], origin[1] - o[1], o[2] - origin[2]], 'turn': [0, 0, 0], 'cubes': []}
        for child in node['children']: walk(child, n, o)

    for node in m['outliner']: walk(node, None, [0, 24, 0])
    anims = {}
    for a in m.get('animations', []):
        moves = {}
        # a folder shrunk to nothing isn't there during this animation
        hidden = [names[w] for w, t in a['animators'].items() if any(k['channel'] == 'scale' and float(k['data_points'][0]['x']) == 0 for k in t.get('keyframes', []))]
        for who, track in a['animators'].items():
            for channel, short, sign in (('rotation', 'turn', (-1, -1, 1)), ('position', 'move', (-1, -1, 1))):
                keys = sorted((k['time'], *(float(k['data_points'][0][c]) * s + 0. for c, s in zip('xyz', sign))) for k in track.get('keyframes', []) if k['channel'] == channel)
                if any(any(k[1:]) for k in keys): moves.setdefault(names[who], {})[short] = [list(k) for k in keys]
        anims[key(a['name'])] = {'length': a['length'], 'loop': a['loop'] == 'loop', 'parts': moves, 'hidden': hidden}
    size = m['resolution']
    (ASSETS / 'npc').mkdir(exist_ok=True)
    json.dump({'texture_size': [size['width'], size['height']], 'parts': parts, 'animations': anims}, open(ASSETS / f'npc/{name}.json', 'w'), indent=1)
    print(name, list(parts), list(anims))


OUT.mkdir(parents=True, exist_ok=True)
member('male')
member('female')
person('hilda', {'hilda': 0, 'hilda_happy': 1})
person('barkeep', {'barkeep': 0, 'barkeep_happy': 1})
person('golly', {'golly': 0})
person('guild_master', {'guild_master': 0})
