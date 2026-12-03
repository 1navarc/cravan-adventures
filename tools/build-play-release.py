#!/usr/bin/env python3
"""Build a signed, non-debuggable Play bundle with credentials supplied privately."""
import argparse
import hashlib
import os
from pathlib import Path
import shutil
import subprocess

parser = argparse.ArgumentParser()
parser.add_argument('--output-dir', required=True)
parser.add_argument('--gradle', help='Optional installed Gradle executable; otherwise use the pinned wrapper')
args = parser.parse_args()
root = Path(__file__).resolve().parents[1]
for name in ('CRAVAN_UPLOAD_KEY', 'CRAVAN_UPLOAD_PASSWORD', 'CRAVAN_PLAY_PUBLIC_KEY', 'ANDROID_HOME', 'JAVA_HOME'):
    if not os.environ.get(name):
        parser.error('Set ' + name + ' before building; never commit signing credentials.')
subprocess.run([args.gradle or str(root / 'android/gradlew'), '--no-daemon', '--no-watch-fs',
                '--max-workers=2', 'bundleRelease', 'assembleRelease', 'lintRelease'],
               cwd=root / 'android', check=True)
output = Path(args.output_dir).resolve()
output.mkdir(parents=True, exist_ok=True)
for source, name in [('bundle/release/app-release.aab', 'Cravan-Adventures-Play-Internal-Test.aab'),
                     ('apk/release/app-release.apk', 'Cravan-Adventures-Release.apk')]:
    dest = output / name
    shutil.copy2(root / 'android/app/build/outputs' / source, dest)
    digest = hashlib.sha256(dest.read_bytes()).hexdigest()
    dest.with_suffix(dest.suffix + '.sha256').write_text(digest + '  ' + name + '\n')
    print(name, dest.stat().st_size, 'bytes; SHA-256', digest)
print('Artifacts built. Play Console review and account setup are separate steps.')
