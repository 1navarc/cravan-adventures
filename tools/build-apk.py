#!/usr/bin/env python3
"""Build the dependency-free Android shell using the official SDK command-line tools.
The signing key is supplied by the caller and is never copied into the repository.
"""
import argparse, os, pathlib, shutil, subprocess, zipfile, xml.etree.ElementTree as ET
p=argparse.ArgumentParser()
p.add_argument('--sdk',default=os.environ.get('ANDROID_HOME'))
p.add_argument('--platform',default='android-37.0')
p.add_argument('--build-tools',default='36.0.0')
p.add_argument('--work',required=True)
p.add_argument('--output',required=True)
p.add_argument('--key',required=True)
p.add_argument('--alias',default='paperpeak')
p.add_argument('--shelf',default='https://raw.githubusercontent.com/1navarc/cravan-adventures/main/')
p.add_argument('--release-mode',action='store_true',help='Disable debugging for device QA; Play uploads use Gradle bundleRelease.')
a=p.parse_args()
if not a.sdk: p.error('Set ANDROID_HOME or pass --sdk')
root=pathlib.Path(__file__).resolve().parents[1]
version=dict(line.split('=',1) for line in (root/'android/version.properties').read_text().splitlines() if '=' in line)
if a.release_mode and a.shelf != 'https://raw.githubusercontent.com/1navarc/cravan-adventures/main/':
 p.error('Release mode requires the production HTTPS shelf')
src=root/'android/app/src/main'
work=pathlib.Path(a.work).resolve();work.mkdir(parents=True,exist_ok=True)
sdk=pathlib.Path(a.sdk);bt=sdk/'build-tools'/a.build_tools;android=sdk/'platforms'/a.platform/'android.jar'
java=pathlib.Path(os.environ['JAVA_HOME'])/'bin' if os.environ.get('JAVA_HOME') else None
javac=str(java/'javac') if java else 'javac'
def run(*args): subprocess.run([str(x) for x in args],check=True)
ns='http://schemas.android.com/apk/res/android';ET.register_namespace('android',ns)
tree=ET.parse(src/'AndroidManifest.xml');manifest=tree.getroot();manifest.set('package','com.cravan.adventures')
app=manifest.find('application');app.set('{'+ns+'}usesCleartextTraffic','true' if a.shelf.startswith('http://') else 'false')
app.set('{'+ns+'}debuggable','false' if a.release_mode else 'true')
tree.write(work/'AndroidManifest.xml',encoding='utf-8',xml_declaration=True)
for name in ['generated','classes','dex']: (work/name).mkdir(exist_ok=True)
run(bt/'aapt2','compile','--dir',src/'res','-o',work/'resources.zip')
run(bt/'aapt2','link','-o',work/'resources.apk','-I',android,'--manifest',work/'AndroidManifest.xml','--java',work/'generated','--min-sdk-version',version['minSdk'],'--target-sdk-version',version['targetSdk'],'--version-code',version['versionCode'],'--version-name',version['versionName'],'-A',src/'assets',work/'resources.zip')
config=work/'generated/com/cravan/adventures/BuildConfig.java'
import json
config.write_text('package com.cravan.adventures; public final class BuildConfig { public static final boolean DEBUG = '+str(not a.release_mode).lower()+'; public static final String SHELF_URL = '+json.dumps(a.shelf)+'; }\n')
sources=list((src/'java').rglob('*.java'))+list((work/'generated').rglob('*.java'))
run(javac,'-source','17','-target','17','-encoding','UTF-8','-classpath',android,'-d',work/'classes',*sources)
run(bt/'d8','--lib',android,'--min-api','23','--output',work/'dex',*list((work/'classes').rglob('*.class')))
shutil.copy2(work/'resources.apk',work/'unsigned.apk')
with zipfile.ZipFile(work/'unsigned.apk','a',zipfile.ZIP_DEFLATED) as z:
 for dex in (work/'dex').glob('*.dex'): z.write(dex,dex.name)
run(bt/'zipalign','-P','16','-f','4',work/'unsigned.apk',work/'aligned.apk')
output=pathlib.Path(a.output).resolve();output.parent.mkdir(parents=True,exist_ok=True)
# This project uses its existing development signing key. Release keys must use a separate release process.
run(bt/'apksigner','sign','--ks',a.key,'--ks-key-alias',a.alias,'--ks-pass','env:CRAVAN_KEY_PASSWORD','--key-pass','env:CRAVAN_KEY_PASSWORD','--out',output,work/'aligned.apk')
run(bt/'apksigner','verify','--verbose',output)
print('Built',output)
