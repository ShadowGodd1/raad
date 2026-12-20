#!/usr/bin/env python3
"""Generate a CycloneDX 1.5 SBOM for the Raad release runtime classpath.

Usage (from the repository root):
    ./gradlew :app:dependencies --configuration releaseRuntimeClasspath > deps.log
    python scripts/gen_sbom.py --version 1.0.0

Reads deps.log (PowerShell UTF-16 or UTF-8 redirect), resolves licences from the Gradle cache POMs,
and writes dist/raad-<version>-sbom.cdx.json with the APK SHA-256 and filename.
"""
import argparse
import re, os, json, glob, hashlib, uuid, datetime, sys
import xml.etree.ElementTree as ET
sys.stdout.reconfigure(encoding='utf-8', errors='replace')

ap = argparse.ArgumentParser()
ap.add_argument('--version', default='1.0.0')
ap.add_argument('--apk', default=None)
ap.add_argument('--out', default=None)
args = ap.parse_args()
version = args.version
apk = args.apk or f'dist/Raad-{version}.apk'
out_path = args.out or f'dist/raad-{version}-sbom.cdx.json'
raw = open('deps.log', 'rb').read()
try:
    s = raw.decode('utf-16')
except UnicodeError:
    s = raw.decode('utf-8', errors='replace')
s = s.replace('\r\n', '\n').replace('\r', '\n')
i = s.find('releaseRuntimeClasspath - Runtime classpath')
j = s.find('\n\n', i)
block = s[i:j]
coords = {}
for line in block.split('\n')[1:]:
    m = re.search(r'([A-Za-z0-9_.\-]+):([A-Za-z0-9_.\-]+):([A-Za-z0-9_.\-+]+)(?:\s*->\s*([A-Za-z0-9_.\-+]+))?', line)
    if not m:
        continue
    if line.rstrip().endswith('(c)'):
        continue
    g, a, v = m.group(1), m.group(2), m.group(4) or m.group(3)
    coords[(g, a)] = v
cache = os.path.expanduser(r'~\.gradle\caches\modules-2\files-2.1')

def pom_licenses(g, a, v):
    base = os.path.join(cache, g, a, v)
    names = set()
    for p in glob.glob(os.path.join(base, '*', '*.pom'))[:2]:
        try:
            root = ET.parse(p).getroot()
            ns = {'m': 'http://maven.apache.org/POM/4.0.0'}
            lic = root.findall('.//m:licenses/m:license', ns) or root.findall('.//licenses/license')
            for l in lic:
                nm = ''
                for ch in l:
                    if ch.tag.split('}')[-1] == 'name' and ch.text:
                        nm = ch.text.strip()
                if nm:
                    names.add(nm)
            if names:
                break
        except Exception:
            pass
    return sorted(names)

def lic_obj(n):
    return {'license': {'name': n}}

LICENSE_OVERRIDES = {
    ('com.batoulapps.adhan', 'adhan'): ['MIT'],
    ('net.zetetic', 'sqlcipher-android'): ['BSD-3-Clause'],
    ('com.google.guava', 'listenablefuture'): ['Apache-2.0'],
}
comps = []
nolic = []
for (g, a), v in sorted(coords.items()):
    names = pom_licenses(g, a, v) or LICENSE_OVERRIDES.get((g, a), [])
    if not names:
        nolic.append(f'{g}:{a}:{v}')
    lics = [lic_obj(n) for n in names] or [{'license': {'name': 'NOASSERTION'}}]
    comps.append({
        'type': 'library', 'bom-ref': f'pkg:maven/{g}/{a}@{v}', 'group': g, 'name': a, 'version': v,
        'purl': f'pkg:maven/{g}/{a}@{v}', 'scope': 'required', 'licenses': lics,
    })
h = hashlib.sha256(open(apk, 'rb').read()).hexdigest()
sbom = {
    'bomFormat': 'CycloneDX', 'specVersion': '1.5', 'serialNumber': 'urn:uuid:' + str(uuid.uuid4()), 'version': 1,
    'metadata': {
        'timestamp': datetime.datetime.now(datetime.timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ'),
        'tools': {'components': [{'type': 'application', 'name': 'Raad SBOM generator', 'version': '1.0.0'}]},
        'component': {
            'type': 'application', 'bom-ref': f'com.adnan.akos@{version}', 'name': 'Raad', 'version': version,
            'purl': f'pkg:generic/com.adnan.akos@{version}',
            'properties': [{'name': 'akos:apk:sha256', 'value': h}, {'name': 'akos:apk:filename', 'value': 'Raad-1.0.0.apk'}],
        },
    },
    'components': comps,
}
open(out_path, 'w', encoding='utf-8', newline='\n').write(json.dumps(sbom, indent=2))
print('wrote', out_path, '- components', len(comps), 'without pom license', len(nolic))
print('\n'.join(nolic[:20]))
