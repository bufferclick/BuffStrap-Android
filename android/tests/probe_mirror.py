#!/usr/bin/env python3
"""Exercise APKPure's current compatible single-APK flow, without publishing the APK."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import urllib.parse
import urllib.request

CERTS = {'44932ea35a17a267372d71b54d1a0cb3da0dca5113e94406ae2fe18090ba1477',
         '2bebd189e8d3106401347056c93d045b61e20e22d0c3cbed85474aeb00a3d12a'}
API = 'https://tapi.pureapk.com/v3/get_app_his_version?package_name=com.roblox.client&hl=en'
HEADERS = {'User-Agent': 'Dalvik/2.1.0 (Linux; U; Android 13; Pixel 5); APKPure/3.20.34 (Aegon)',
           'Ual-Access-Businessid': 'projecta',
           'Ual-Access-ProjectA': json.dumps({'device_info': {'abis': ['arm64-v8a','armeabi-v7a','x86_64'], 'os_ver':'33','platform':1,'language':'en-US'}, 'host_app_info': {'pkg_name':'com.apkpure.aegon','sdk_ver':'3.20.34','version_code':3203427,'version_name':'3.20.34'}})}
class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        raise ValueError('Unexpected HTTP redirect')
opener = urllib.request.build_opener(NoRedirect)
with opener.open(urllib.request.Request(API, headers=HEADERS), timeout=30) as response:
    body = response.read(2097153)
if len(body) > 2097152: raise ValueError('Metadata exceeds 2 MB')
entries = json.loads(body)['version_list']
compatible = [v for v in entries if v.get('package_name') == 'com.roblox.client' and 'arm64-v8a' in v.get('native_code', []) and v.get('asset', {}).get('type', '').upper() in ('APK', 'XAPK')]
apks = [v for v in compatible if v['asset']['type'].upper() == 'APK']
meta = max(apks, key=lambda v:int(v['version_code']))
if int(meta['version_code']) < max(int(v['version_code']) for v in compatible): raise ValueError('Newer split bundle available; refuse stale APK')
a = meta['asset']; url = urllib.parse.urlsplit(a['url']); size = int(a['size']); digest_expected = a['file_sha256'].lower()
assert re.fullmatch(r'[0-9]+(?:\.[0-9]+){1,4}', meta['version_name'])
assert re.fullmatch(r'[0-9a-f]{64}', digest_expected)
assert 1024 * 1024 <= size <= 1024 * 1024 * 1024
assert url.scheme == 'https' and url.hostname == 'data.winudf.com' and url.path.startswith('/APK/')
assert url.username is None and url.password is None and url.port in (None, 443)
with tempfile.TemporaryDirectory() as directory:
    apk = Path(directory) / 'roblox.apk'; digest = hashlib.sha256(); total = 0
    with opener.open(urllib.request.Request(a['url'],headers={'User-Agent': HEADERS['User-Agent']}), timeout=60) as response, apk.open('wb') as out:
        while block := response.read(1024 * 1024):
            total += len(block)
            if total > size: raise ValueError('APK exceeds advertised size')
            digest.update(block); out.write(block)
    if total != size or digest.hexdigest() != digest_expected: raise ValueError('APK size or digest mismatch')
    sdk = Path(os.environ['ANDROID_HOME']) / 'build-tools' / '35.0.0'
    certs = subprocess.check_output([str(sdk / 'apksigner'), 'verify', '--print-certs', str(apk)], text=True, stderr=subprocess.STDOUT)
    actual = set(re.findall(r'^Signer(?: #\d+| \(minSdkVersion=[^\n]+\)) certificate SHA-256 digest: ([0-9a-f]{64})$', certs, re.MULTILINE))
    if not actual or not actual.issubset(CERTS):
        print('apksigner verification details:', certs)
        raise ValueError('APK cryptographic signature or certificate mismatch')
    badging = subprocess.check_output([str(sdk / 'aapt'), 'dump', 'badging', str(apk)], text=True)
    first = badging.splitlines()[0]
    if "name='com.roblox.client'" not in first or f"versionCode='{meta['version_code']}'" not in first or f"versionName='{meta['version_name']}'" not in first: raise ValueError('APK package or version differs from mirror metadata')
    if "'arm64-v8a'" not in badging: raise ValueError('Missing ARM64 ABI')
    print('APKPure integration probe passed:', meta['version_name'], size, 'bytes, signature verified')
