"""structures/guild_hall.nbt is the hall as it was saved with a structure block. This makes the copy the game places in the world:
guild members out (new ones come every time), and the air around the building out, so that it doesn't cut a cube out of the hills."""
import gzip, struct, io
SRC = 'structures/guild_hall.nbt'; OUT = 'src/main/resources/data/splinterwood_questing/structure/guild_hall.nbt'
CLEAR = 7 # the ground around the building is kept clear up to here

b = io.BytesIO(gzip.open(SRC).read())
rd = lambda f: struct.unpack('>' + f, b.read(struct.calcsize(f)))[0]
F = {1: 'b', 2: 'h', 3: 'i', 4: 'q', 5: 'f', 6: 'd'}
def val(t):
    if t in F: return (t, rd(F[t]))
    if t == 7: return (7, b.read(rd('i')))
    if t == 8: return (8, b.read(rd('H')))
    if t == 9: k = rd('b'); return (9, (k, [val(k) for _ in range(rd('i'))]))
    if t == 10:
        o = {}
        while (k := rd('b')): n = b.read(rd('H')); o[n] = val(k)
        return (10, o)
    if t in (11, 12): n = rd('i'); return (t, [rd('i' if t == 11 else 'q') for _ in range(n)])
def out(v):
    t, x = v
    if t in F: return struct.pack('>' + F[t], x)
    if t == 7: return struct.pack('>i', len(x)) + x
    if t == 8: return struct.pack('>H', len(x)) + x
    if t == 9: return struct.pack('>bi', x[0], len(x[1])) + b''.join(out(i) for i in x[1])
    if t == 10: return b''.join(struct.pack('>bH', i[0], len(n)) + n + out(i) for n, i in x.items()) + b'\0'
    return struct.pack('>i', len(x)) + b''.join(struct.pack('>i' if t == 11 else '>q', i) for i in x)
rd('b'); b.read(rd('H')); root = val(10)[1]

pal = [p[1][b'Name'][1].decode() for p in root[b'palette'][1][1]]
blocks = root[b'blocks'][1][1]
at = {}
for x in blocks:
    p = tuple(i[1] for i in x[1][b'pos'][1][1]); at[p] = pal[x[1][b'state'][1]]
top = {}
for (x, y, z), n in at.items():
    if n != 'minecraft:air': top[x, z] = max(top.get((x, z), -1), y)
def keep(x):
    p = tuple(i[1] for i in x[1][b'pos'][1][1])
    return at[p] != 'minecraft:air' or p[1] < CLEAR or p[1] < top.get((p[0], p[2]), -1)
new = [x for x in blocks if keep(x)]
root[b'blocks'] = (9, (10, new))
ents = root[b'entities'][1][1]
left = []
for e in ents:
    n = e[1][b'nbt'][1]; kind = n[b'id'][1].decode()
    if kind == 'splinterwood_questing:guild_member': continue
    if b'TileX' in n: # paintings: the game finds their wall from the block they hang in, not from their middle
        e[1][b'pos'] = (9, (6, [(6, i[1] + 0.5) for i in e[1][b'blockPos'][1][1]]))
    n.pop(b'UUID', None); left.append(e); print(kind, [round(i[1], 1) for i in e[1][b'pos'][1][1]])
root[b'entities'] = (9, (10, left))
with open(OUT, 'wb') as f: f.write(gzip.compress(b'\x0a\0\0' + out((10, root)), mtime=0))
print(len(blocks), '->', len(new), 'blocks')
