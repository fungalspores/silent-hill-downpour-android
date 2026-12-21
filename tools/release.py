#!/usr/bin/env python3
"""Create the GitHub release and upload the APK + recompa.json. Usage: release.py <tag> <title> <notes.md> assets..."""
import json, os, sys, mimetypes, urllib.request, urllib.parse

owner_repo = 'fungalspores/silent-hill-downpour-android'
tag, title, notes_path, *assets = sys.argv[1:]
tok = os.environ['GITHUB']
H = {'Authorization': 'token ' + tok, 'Accept': 'application/vnd.github+json'}

def api(url, data=None, method=None, headers=None):
    req = urllib.request.Request(url, data=data, method=method or ('POST' if data else 'GET'))
    for k, v in {**H, **(headers or {})}.items():
        req.add_header(k, v)
    with urllib.request.urlopen(req, timeout=300) as r:
        return json.loads(r.read() or b'{}')

body = open(notes_path, encoding='utf-8').read()
rel = api(f'https://api.github.com/repos/{owner_repo}/releases', json.dumps({
    'tag_name': tag, 'target_commitish': 'main', 'name': title, 'body': body,
    'draft': False, 'prerelease': False, 'make_latest': 'true'}).encode())
print('release:', rel['html_url'])
upload = rel['upload_url'].split('{')[0]
for path in assets:
    name = os.path.basename(path)
    ctype = mimetypes.guess_type(name)[0] or 'application/octet-stream'
    if name.endswith('.apk'): ctype = 'application/vnd.android.package-archive'
    r = api(upload + '?' + urllib.parse.urlencode({'name': name}), open(path, 'rb').read(),
            headers={'Content-Type': ctype})
    print(f'  asset: {name} ({r["size"] / 1048576:.1f} MB) {r["state"]}')
