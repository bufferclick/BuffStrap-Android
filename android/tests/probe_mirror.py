#!/usr/bin/env python3
"""Integration probe for the user-approved mirror, run only for Android test releases.

Uses its transient signed URL without logging it; never uploads the downloaded APK.
"""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import urllib.parse
import urllib.request

CERT = '44932ea35a17a267372d71b54d1a0cb3da0dca5113e94406ae2fe18090ba1477'
API = 'https://www.rbxoffsets.com/download/android/latest?json=1'

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        raise ValueError('Unexpected HTTP redirect')

opener = urllib.request.build_opener(NoRedirect)
with opener.open(API, timeout=30) as response:
    body = response.read(65537)
if len(body) > 65536:
    raise ValueError('Mirror metadata exceeds 64 KB')
meta = json.loads(body)
url = urllib.parse.urlsplit(meta['url'])
assert meta['platform'] == 'android' and meta['kind'] == 'apk'
assert re.fullmatch(r'[0-9]+(?:\.[0-9]+){1,4}', meta['version'])
assert re.fullmatch(r'[0-9a-f]{64}', meta['sha256'])
assert 1024 * 1024 <= meta['sizeBytes'] <= 1024 * 1024 * 1024
assert url.scheme == 'https' and url.hostname and url.hostname.endswith('.r2.cloudflarestorage.com')
assert url.username is None and url.password is None and url.port in (None, 443)

with tempfile.TemporaryDirectory() as directory:
    apk = Path(directory) / 'roblox.apk'
    digest = hashlib.sha256()
    total = 0
    with opener.open(meta['url'], timeout=60) as response, apk.open('wb') as out:
        while True:
            block = response.read(1024 * 1024)
            if not block:
                break
            total += len(block)
            if total > meta['sizeBytes']:
                raise ValueError('APK exceeds advertised size')
            digest.update(block)
            out.write(block)
    if total != meta['sizeBytes'] or digest.hexdigest() != meta['sha256']:
        raise ValueError('APK size or digest mismatch')
    sdk = Path(os.environ['ANDROID_HOME']) / 'build-tools' / '35.0.0'
    certs = subprocess.check_output([str(sdk / 'apksigner'), 'verify', '--print-certs', str(apk)], text=True, stderr=subprocess.STDOUT)
    expected = f'Signer #1 certificate SHA-256 digest: {CERT}'
    if expected not in certs or 'Signer #2' in certs:
        print('apksigner verification details:', certs)
        raise ValueError('APK cryptographic signature or certificate mismatch')
    badging = subprocess.check_output([str(sdk / 'aapt'), 'dump', 'badging', str(apk)], text=True)
    first = badging.splitlines()[0]
    if f"name='com.roblox.client'" not in first or f"versionCode='{meta['versionCode']}'" not in first or f"versionName='{meta['version']}'" not in first:
        raise ValueError('APK package or version differs from mirror metadata')
    print('Mirror integration probe passed:', meta['version'], meta['sizeBytes'], 'bytes, signature verified')
