#!/usr/bin/env python3
"""Generate release metadata from the actual, signed APK. No third-party packages."""
import argparse, hashlib, json, re, subprocess
from pathlib import Path
parser=argparse.ArgumentParser()
parser.add_argument('--apk',required=True,type=Path)
parser.add_argument('--aapt',required=True)
parser.add_argument('--output',required=True,type=Path)
parser.add_argument('--tag')
a=parser.parse_args()
badging=subprocess.check_output([a.aapt,'dump','badging',str(a.apk)],text=True)
def value(pattern):
    m=re.search(pattern,badging)
    if not m: raise SystemExit('Cannot read required APK metadata: '+pattern)
    return m.group(1)
package=value(r"^package: name='([^']+)'" )
if package!='com.salatiel.batteryguard': raise SystemExit('Unexpected package')
code=int(value(r"versionCode='([0-9]+)'"))
version=value(r"versionName='([^']+)'" )
sdk=int(value(r"sdkVersion:'([0-9]+)'" ))
if not re.fullmatch(r'[0-9][0-9A-Za-z._+\-]{0,63}',version) or code<=0: raise SystemExit('Invalid version format')
if a.apk.stat().st_size>64*1024*1024: raise SystemExit('APK exceeds updater size limit')
if a.tag and a.tag!='v'+version: raise SystemExit('Tag must be v'+version)
content=a.apk.read_bytes()
result=dict(packageName=package,versionCode=code,versionName=version,minSdk=sdk,apkAsset=a.apk.name,apkSize=len(content),sha256=hashlib.sha256(content).hexdigest())
a.output.parent.mkdir(parents=True,exist_ok=True)
a.output.write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
print('Generated',a.output,'for version',version,'code',code)
