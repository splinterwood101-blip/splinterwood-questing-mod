"""Turns an armor set made in Blockbench into the game's files.

  python3 tools/export_armor.py rookie_fighter

reads blockbench/(set)_armor.bbmodel: the folders HELMET, CHESTPLATE, LEGGINGS and BOOTS, with a folder for each body part
inside, and the texture named (set)_armor.png. Writes the worn model, the texture, and a small 3D item for each piece.
"""
import base64, json, os, re, sys

HERE = os.path.dirname(os.path.dirname(os.path.abspath(__file__))) + '/'
OUT = HERE + 'src/main/resources/assets/splinterwood_questing/'
SET = sys.argv[1]
model = json.load(open(HERE + f'blockbench/{SET}_armor.bbmodel'))
cubes = {e['uuid']: e for e in model['elements']}
groups = {g['uuid']: g for g in model['groups']}
# folder name -> Minecraft's body part and where it turns
PARTS = {'Helmet': ('head', 0, 0), 'Chest': ('body', 0, 0), 'Belt': ('body', 0, 0), 'Right Sleeve': ('right_arm', -5, 2), 'Left Sleeve': ('left_arm', 5, 2),
         'Right Legging': ('right_leg', -1.9, 12), 'Left Legging': ('left_leg', 1.9, 12), 'Right Boot': ('right_leg', -1.9, 12), 'Left Boot': ('left_leg', 1.9, 12)}
LOOK = {'helmet': (31.5, .95), 'chestplate': (19, .8), 'leggings': (9.5, .95), 'boots': (2.5, 1.25)}  # middle height and size of the item

def write(path, what):
    os.makedirs(os.path.dirname(OUT + path), exist_ok=True)
    json.dump(what, open(OUT + path, 'w'), indent=1)

index, texture = next((i, t) for i, t in enumerate(model['textures']) if t['name'] == f'{SET}_armor.png')
size = [model['resolution']['width'], model['resolution']['height']]
for folder in ('models/armor', 'item'):
    os.makedirs(OUT + 'textures/' + folder, exist_ok=True)
    open(OUT + f'textures/{folder}/{SET}_armor.png', 'wb').write(base64.b64decode(texture['source'].split(',')[1]))

worn = {}
for piece in model['outliner']:
    name = groups[piece['uuid']]['name'].lower()
    if name not in LOOK: continue
    parts, item = worn.setdefault(name, {}), []
    middle, scale = LOOK[name]
    for folder in piece['children']:
        label = groups[folder['uuid']]['name']
        part, px, py = PARTS[label]
        for key in folder['children']:
            c = cubes[key]
            a, b, grow = c['from'], c['to'], c.get('inflate', 0)
            if any(c.get('rotation') or [0]): sys.exit(f"'{c['name']}' in {label} is rotated: not supported yet")
            if any(f.get('texture') != index for f in c['faces'].values()): sys.exit(f"'{c['name']}' in {label} doesn't use {SET}_armor.png")
            parts.setdefault(part, []).append({'at': [round(-b[0] - px, 3), round(24 - b[1] - py, 3), a[2]], 'size': [round(b[i] - a[i]) for i in range(3)],
                                               'grow': grow, 'uv': c['uv_offset'], 'mirror': bool(c.get('mirror_uv'))})
            move = [8, 8 - middle, 8]
            item.append({'from': [round(a[i] - grow + move[i], 3) for i in range(3)], 'to': [round(b[i] + grow + move[i], 3) for i in range(3)],
                         'faces': {f: {'uv': [round(v * 16 / size[i % 2], 4) for i, v in enumerate(d['uv'])], 'texture': '#0'} for f, d in c['faces'].items()}})
    s = lambda k, turn, up=0: {'rotation': turn, 'translation': [0, up, 0], 'scale': [round(scale * k, 3)] * 3}
    write(f'models/item/{SET}_{name}.json', {'credit': 'Made with Blockbench', 'texture_size': size, 'gui_light': 'side',
        'textures': {'0': f'splinterwood_questing:item/{SET}_armor', 'particle': '#0'}, 'elements': item,
        'display': {'gui': s(1, [15, 205, 0]), 'fixed': s(.8, [0, 0, 0]), 'ground': s(.5, [0, 0, 0], 2),
                    'thirdperson_righthand': s(.45, [60, 0, 0], 2), 'thirdperson_lefthand': s(.45, [60, 0, 0], 2),
                    'firstperson_righthand': s(.5, [0, 200, 0], 2), 'firstperson_lefthand': s(.5, [0, 160, 0], 2)}})
write(f'armor/{SET}.json', {'texture_size': size, 'pieces': worn})
print(SET, {k: sum(map(len, v.values())) for k, v in worn.items()})
