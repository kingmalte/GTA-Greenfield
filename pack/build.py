#!/usr/bin/env python3
"""Builds the modpack.

    python3 pack/build.py                                  dist/Greenfield-Stories-<version>.mrpack
    python3 pack/build.py --storybound-jar storybound.jar  the same with Storybound inside
    python3 pack/build.py --update                         writes mods.lock.json anew from mods.json

The .mrpack opens in the Modrinth App, Prism Launcher, ATLauncher and others. Mods from Modrinth are only linked,
with their checksums; the launcher downloads them. Needs Streetlife's jar: (cd mod && ./gradlew build).
"""
import argparse
import hashlib
import json
import re
import urllib.request
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
MODS = json.load(open(HERE / 'mods.json'))
LOCK = HERE / 'mods.lock.json'


def update():
    files = []
    for m in MODS['mods']:
        req = urllib.request.Request(f'https://api.modrinth.com/v2/version/{m["version"]}', headers={'User-Agent': 'greenfield-stories-pack'})
        v = json.load(urllib.request.urlopen(req, timeout=30))
        assert '1.21.1' in v['game_versions'] and 'neoforge' in v['loaders'], m['name']
        f = next((f for f in v['files'] if f['primary']), v['files'][0])
        files.append({'path': 'mods/' + f['filename'], 'hashes': {k: f['hashes'][k] for k in ('sha1', 'sha512')},
                      'env': {'client': m.get('client', 'required'), 'server': m.get('server', 'required')}, 'downloads': [f['url']], 'fileSize': f['size']})
        needs = [d['project_id'] for d in v['dependencies'] if d['dependency_type'] == 'required']
        missing = [d for d in needs if d not in {x['project'] for x in MODS['mods']}]
        print(f'{m["name"]:24} {v["version_number"]}' + (f'   MISSING: {missing}' if missing else ''))
    LOCK.write_text(json.dumps(files, indent=2) + '\n')


def add(z, name, data):
    info = zipfile.ZipInfo(name, (2024, 1, 1, 0, 0, 0))
    info.compress_type = zipfile.ZIP_DEFLATED
    info.external_attr = 0o644 << 16
    z.writestr(info, data)


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument('--update', action='store_true')
    a.add_argument('--storybound-jar', type=Path)
    a.add_argument('--out', type=Path, default=ROOT / 'dist')
    a = a.parse_args()
    if a.update:
        update()
    mod_version = re.search(r'mod_version\s*=\s*(\S+)', (ROOT / 'mod/gradle.properties').read_text()).group(1)
    jar = ROOT / f'mod/build/libs/streetlife-{mod_version}.jar'
    if not jar.exists():
        raise SystemExit(f'{jar} is missing. Build it first: (cd mod && ./gradlew build)')
    index = {
        'formatVersion': 1, 'game': 'minecraft', 'versionId': MODS['version'], 'name': MODS['name'], 'summary': MODS['summary'],
        'files': json.load(open(LOCK)),
        'dependencies': {'minecraft': '1.21.1', 'neoforge': MODS['neoforge']},
    }
    overrides = {f.relative_to(HERE).as_posix(): f.read_bytes() for d in ('overrides', 'client-overrides', 'server-overrides') for f in sorted((HERE / d).rglob('*')) if f.is_file()}
    overrides[f'overrides/mods/{jar.name}'] = jar.read_bytes()
    if a.storybound_jar:
        with zipfile.ZipFile(a.storybound_jar) as z:
            assert 'modId = "storybound"' in z.read('META-INF/neoforge.mods.toml').decode().replace('modId="', 'modId = "'), 'This is not Storybound'
        overrides[f'overrides/mods/{a.storybound_jar.name}'] = a.storybound_jar.read_bytes()
    a.out.mkdir(parents=True, exist_ok=True)
    out = a.out / f'Greenfield-Stories-{MODS["version"]}{"-with-storybound" if a.storybound_jar else ""}.mrpack'
    with zipfile.ZipFile(out, 'w') as z:
        add(z, 'modrinth.index.json', json.dumps(index, indent=2, ensure_ascii=False))
        for name, data in overrides.items():
            add(z, name, data)
    print(f'{out.relative_to(ROOT) if out.is_relative_to(ROOT) else out}: {len(index["files"])} linked mods, {len(overrides)} own files, {out.stat().st_size / 1e6:.1f} MB, sha256 {hashlib.sha256(out.read_bytes()).hexdigest()[:16]}')


if __name__ == '__main__':
    main()
