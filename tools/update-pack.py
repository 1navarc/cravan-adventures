#!/usr/bin/env python3
"""After changing a game's files: raise its version, rebuild manifest.txt and update both catalogs.

  python3 tools/update-pack.py golden-crane --name 0.3
"""
import argparse
import hashlib
import json
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument('id')
parser.add_argument('--name', required=True, help='Version name shown in the library, such as 0.3')
args = parser.parse_args()
root = Path(__file__).resolve().parents[1]
pack = root / 'packs' / args.id
catalogs = [root / 'catalog.json', root / 'android/app/src/main/assets/library/catalog.json']
entry = next(p for p in json.loads(catalogs[0].read_text())['packs'] if p['id'] == args.id)
version = entry['version'] + 1
files = sorted((p for p in (pack / 'files').rglob('*') if p.is_file()), key=lambda p: p.relative_to(pack / 'files').as_posix())
rows = [(hashlib.sha1(p.read_bytes()).hexdigest(), p.stat().st_size, p.relative_to(pack / 'files').as_posix()) for p in files]
(pack / 'manifest.txt').write_text('cravan-pack 1\nid %s\nversion %d\n' % (args.id, version) + ''.join('%s %d %s\n' % r for r in rows))
for path in catalogs:
    data = json.loads(path.read_text())
    p = next(p for p in data['packs'] if p['id'] == args.id)
    p.update(version=version, versionName=args.name, bytes=sum(r[1] for r in rows), files=len(rows))
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n')
print(args.id, 'version', version, args.name, len(rows), 'files')
