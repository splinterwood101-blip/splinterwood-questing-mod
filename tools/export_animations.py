"""Turns the Blockbench animation files into the files the game plays. Run it after saving in Blockbench:

    python3 tools/export_animations.py

  blockbench/(fighter, spear, trident, mace)_player_animations.bbmodel   what everyone else sees (third person)
  blockbench/(fighter, spear, trident, mace)_first_person.bbmodel        what you see: the arms, seen from the middle of the SCREEN guide

Every movement is worked out exactly as Blockbench shows it (body lean, smooth in-betweens and all) and written out as
one plain pose per part, 40 times a second, so the game can't show anything different. Parts an animation doesn't touch
are left alone: your legs keep walking while you block, and your head keeps looking around."""
import json, math, os
HERE = os.path.dirname(os.path.abspath(__file__)) + '/../'
FILES = ['fighter', 'spear', 'trident', 'mace']
OUT = HERE + 'src/main/resources/assets/splinterwood_questing/player_animations/fighter.json'
PARTS = {'Head': 'head', 'Body': 'torso', 'Right Arm': 'right_arm', 'Left Arm': 'left_arm', 'Right Leg': 'right_leg', 'Left Leg': 'left_leg'}
RATE = 40

def num(v):
    try: return float(v)
    except (TypeError, ValueError): return 0.0
def mul(a, b): return [[sum(a[i][k] * b[k][j] for k in range(4)) for j in range(4)] for i in range(4)]
def matrix(rot, pos):
    x, y, z = (math.radians(v) for v in rot)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    return [[cz*cy, cz*sy*sx - sz*cx, cz*sy*cx + sz*sx, pos[0]], [sz*cy, sz*sy*sx + cz*cx, sz*sy*cx - cz*sx, pos[1]],
            [-sy, cy*sx, cy*cx, pos[2]], [0, 0, 0, 1]]
def angles(m): return [math.degrees(v) for v in (math.atan2(m[2][1], m[2][2]), math.asin(max(-1, min(1, -m[2][0]))), math.atan2(m[1][0], m[0][0]))]
def nearest(e, prev):
    """the same turn, written with the angles closest to the last frame's (so nothing spins the long way round)"""
    options = []
    for c in (e, [e[0] + 180, 180 - e[1], e[2] + 180]):
        c = [v + 360 * round((p - v) / 360) for v, p in zip(c, prev)]
        options.append((sum(abs(a - b) for a, b in zip(c, prev)), c))
    return min(options)[1]

def spline(p, t):
    at = (len(p) - 1) * t; i = min(int(at), len(p) - 2); w = at - i
    a, b, c, d = p[max(i - 1, 0)], p[i], p[i + 1], p[min(i + 2, len(p) - 1)]
    v0, v1 = (c - a) / 2, (d - b) / 2
    return (2*b - 2*c + v0 + v1) * w**3 + (-3*b + 3*c - 2*v0 - v1) * w*w + v0 * w + b
def bezier(b, a, axis, i, t):
    def handle(k, side, dt): return num((k.get(f'bezier_{side}_time') or [dt] * 3)[i]), num((k.get(f'bezier_{side}_value') or [0] * 3)[i])
    span = a['time'] - b['time']; (rt, rv), (lt, lv) = handle(b, 'right', .1), handle(a, 'left', -.1)
    ts = [b['time'], b['time'] + min(max(rt, 0), span), a['time'] + max(min(lt, 0), -span), a['time']]
    vs = [value(b, axis, -1), value(b, axis, -1) + rv, value(a, axis, 0) + lv, value(a, axis, 0)]
    f = lambda p, u: (1-u)**3*p[0] + 3*(1-u)**2*u*p[1] + 3*(1-u)*u*u*p[2] + u**3*p[3]
    lo, hi = 0.0, 1.0
    for _ in range(30):
        mid = (lo + hi) / 2
        if f(ts, mid) < t: lo = mid
        else: hi = mid
    return f(vs, lo)
def value(k, axis, which): return num(k['data_points'][which].get(axis))
def sample(track, channel, t):
    ks = sorted((k for k in (track or {}).get('keyframes', []) if k['channel'] == channel), key=lambda k: k['time'])
    if not ks: return None
    if t <= ks[0]['time']: return [value(ks[0], a, 0) for a in 'xyz']
    if t >= ks[-1]['time']: return [value(ks[-1], a, -1) for a in 'xyz']
    i = max(j for j, k in enumerate(ks) if k['time'] <= t); b, a = ks[i], ks[i + 1]
    f = (t - b['time']) / (a['time'] - b['time']); kinds = (b.get('interpolation'), a.get('interpolation')); out = []
    for n, axis in enumerate('xyz'):
        if kinds[0] == 'step': v = value(b, axis, -1)
        elif 'catmullrom' in kinds:
            before = [value(ks[i - 1], axis, -1)] if i > 0 else []
            after = [value(ks[i + 2], axis, 0)] if i + 2 < len(ks) else []
            p = before + [value(b, axis, -1), value(a, axis, 0)] + after
            v = spline(p, (f + len(before)) / (len(p) - 1))
        elif 'bezier' in kinds: v = bezier(b, a, axis, n, t)
        else: v = value(b, axis, -1) * (1 - f) + value(a, axis, 0) * f
        out.append(v)
    return out

groups = {}
def animations(kind):
    """every animation in every file of a kind, with its file's parts ready for pose()"""
    global model, groups
    for name in FILES:
        model = json.load(open(HERE + f'blockbench/{name}_{kind}.bbmodel'))
        groups = {g['uuid']: g for g in model['groups']}
        yield from model['animations']
def undo(m):
    r = [[m[j][i] for j in range(3)] for i in range(3)]
    return [r[i] + [-sum(r[i][k] * m[k][3] for k in range(3))] for i in range(3)] + [[0, 0, 0, 1]]
def pose(anim, t):
    """part -> (its matrix, how far its joint moved, whether it or something above it is animated, whether it is itself)"""
    out, arm = {}, None
    def walk(nodes, parent, pivot, moved, holder=None):
        nonlocal arm
        for node in nodes:
            if isinstance(node, str): continue
            g = groups[node['uuid']]; o = [num(v) for v in g['origin']]; track = anim['animators'].get(node['uuid'])
            own = bool(track and track.get('keyframes'))
            r = [num(a) + b for a, b in zip(g.get('rotation') or [0] * 3, sample(track, 'rotation', t) or [0] * 3)]
            p = sample(track, 'position', t) or [0] * 3
            m = mul(parent, matrix(r, [a - b + c for a, b, c in zip(o, pivot, p)]))
            if g['name'] in PARTS: out[PARTS[g['name']]] = (m, [m[i][3] - o[i] for i in range(3)], moved or own, own)
            if g['name'] == 'Right Arm': arm = (m, o)
            if g['name'] in ('Sword Wrist', 'Weapon Wrist'): out['sword'] = (arm, m, o)
            elif holder and own:
                # the weapon itself was moved inside the wrist too: the same as the wrist having done it
                rest = matrix([num(v) for v in g.get('rotation') or [0] * 3], [a - b for a, b in zip(o, holder)])
                out['sword'] = (arm, mul(m, undo(rest)), holder)
            walk(node['children'], m, o, moved or own, o if g['name'] in ('Sword Wrist', 'Weapon Wrist') else None)
    walk(model['outliner'], matrix([0] * 3, [0] * 3), [0] * 3, False)
    return out

# ---- turns as quaternions, for the parts the mod moves itself ----
def quaternion(m):
    t = m[0][0] + m[1][1] + m[2][2]
    if t > 0: r = math.sqrt(1 + t) * 2; q = [(m[2][1] - m[1][2]) / r, (m[0][2] - m[2][0]) / r, (m[1][0] - m[0][1]) / r, r / 4]
    else:
        i = max(range(3), key=lambda n: m[n][n]); j, k = (i + 1) % 3, (i + 2) % 3
        r = math.sqrt(max(1e-9, 1 + m[i][i] - m[j][j] - m[k][k])) * 2; q = [0, 0, 0, (m[k][j] - m[j][k]) / r]
        q[i] = r / 4; q[j] = (m[j][i] + m[i][j]) / r; q[k] = (m[k][i] + m[i][k]) / r
    return q
def frame(pos, m): return [round(v, 3) + 0.0 for v in pos] + [round(v, 5) + 0.0 for v in quaternion(m)]
def sword(p):
    """how the wrist moves the sword inside the hand: the turn and shift, seen from the arm's joint"""
    if 'sword' not in p: return [0, 0, 0, 0, 0, 0, 1]
    (a, ao), w, wo = p['sword']
    turn = [[sum(a[k][i] * w[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
    at = [sum(a[k][i] * (w[k][3] - a[k][3]) for k in range(3)) for i in range(3)]
    rest = [wo[n] - ao[n] for n in range(3)]
    return frame([at[n] - sum(turn[n][k] * rest[k] for k in range(3)) for n in range(3)], turn)

out = {'format_version': '1.8.0', 'animations': {}}
for anim in animations('player_animations'):
    frames = max(1, round(anim['length'] * RATE)); bones, prev = {}, {}
    for i in range(frames + 1):
        t = min(i / RATE, anim['length']); key = str(round(t, 4))
        parts = pose(anim, t); parts.pop('sword', None)   # the sword is moved by the mod itself, below
        for part, (m, moved, any_, own) in parts.items():
            if not any_: continue
            bone = bones.setdefault(part, {'position': {}})
            bone['position'][key] = [round(v, 4) + 0.0 for v in (-moved[0], moved[1], moved[2])]
            if part == 'head' and not own: continue   # only carried along by the body: keep looking where you look
            e = prev[part] = nearest(angles(m), prev.get(part, [0, 0, 0]))
            bone.setdefault('rotation', {})[key] = [round(v, 3) + 0.0 for v in (-e[0], -e[1], e[2])]
    for bone in bones.values():
        for channel, keys in bone.items():
            if len({tuple(v) for v in keys.values()}) == 1: bone[channel] = {'0': next(iter(keys.values()))}
    out['animations'][anim['name']] = {'loop': True if anim['loop'] == 'loop' else 'hold_on_last_frame', 'animation_length': anim['length'], 'bones': bones}
# nothing moves: gives the arms time to ease back to normal after a move
out['animations']['relax'] = {'loop': False, 'animation_length': 0.3, 'bones': {}}
os.makedirs(os.path.dirname(OUT), exist_ok=True)
json.dump(out, open(OUT, 'w'), separators=(',', ':'))
for n, a in out['animations'].items(): print(f"{n}: {a['animation_length']}s, moves {', '.join(a['bones'])}")

wrist = {}
for anim in animations('player_animations'):
    frames = max(1, round(anim['length'] * RATE))
    poses = [pose(anim, min(i / RATE, anim['length'])) for i in range(frames + 1)]
    # 'right' is where the sword arm is (measured from between the feet): the trail needs it
    wrist[anim['name']] = {'loop': anim['loop'] == 'loop', 'right': [frame([p['right_arm'][0][n][3] for n in range(3)], p['right_arm'][0]) for p in poses], 'sword': [sword(p) for p in poses]}
def save(name, anims):
    path = HERE + 'src/main/resources/assets/splinterwood_questing/fighter/' + name + '.json'
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump({'frames_per_second': RATE, 'animations': anims}, open(path, 'w'), separators=(',', ':'))
save('sword_wrist', wrist)

# ---- first person: where each arm is, seen from the camera ----
first = {}
for anim in animations('first_person'):
    camera = next(g['origin'] for g in model['groups'] if g['name'].startswith('SCREEN'))
    frames = max(1, round(anim['length'] * RATE)); arms = {'right': [], 'left': []}; blade = []
    for i in range(frames + 1):
        p = pose(anim, min(i / RATE, anim['length']))
        for side, frames_ in arms.items():
            m = p[side + '_arm'][0]
            frames_.append(frame([m[n][3] - num(camera[n]) for n in range(3)], m))
        blade.append(sword(p))
    first[anim['name']] = {'loop': anim['loop'] == 'loop', **arms, 'sword': blade}
save('first_person', first)
print('first person:', ', '.join(first))
