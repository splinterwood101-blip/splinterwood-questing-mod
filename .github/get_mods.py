"""Gets the furniture mods that the guild hall is built with, for the picture test only."""
import json, pathlib, urllib.request, urllib.parse
API = 'https://api.modrinth.com/v2'
out = pathlib.Path('run/mods'); out.mkdir(parents=True, exist_ok=True)
def get(url): return urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent': 'splinterwood-questing-mod test build'}), timeout=60)
q = '?loaders=' + urllib.parse.quote('["neoforge"]') + '&game_versions=' + urllib.parse.quote('["1.21.1"]')
done = set()
def add(project, version=None):
    if project in done: return
    done.add(project)
    try:
        v = json.load(get(f'{API}/version/{version}')) if version else json.load(get(f'{API}/project/{project}/version{q}'))[0]
    except Exception as e:
        print('NOT FOUND', project, e); return
    done.add(v['project_id'])
    f = next((f for f in v['files'] if f['primary']), v['files'][0])
    (out / f['filename']).write_bytes(get(f['url']).read()); print('got', f['filename'])
    for d in v['dependencies']:
        if d['dependency_type'] == 'required' and d['project_id']: add(d['project_id'])
def search(name):
    hits = json.load(get(f'{API}/search?limit=8&query=' + urllib.parse.quote(name) + '&facets=' + urllib.parse.quote('[["versions:1.21.1"],["categories:neoforge"]]')))['hits']
    print(name, [h['slug'] for h in hits]); return hits
for p in ('handcrafted', 'supplementaries'): add(p)
for h in search("Let's Do Brewery"):
    if 'brewery' in h['slug'] and 'farm' in h['slug']: add(h['slug']); break
else: print('NO BREWERY')
