#!/usr/bin/env python3
"""Build a sideload/QA APK with Gradle so the Play Billing dependency is packaged."""
import argparse, os, pathlib, shutil, subprocess
p = argparse.ArgumentParser()
p.add_argument('--sdk', default=os.environ.get('ANDROID_HOME'))
p.add_argument('--platform', default='android-37.0')
p.add_argument('--build-tools', default='36.0.0')
p.add_argument('--work', required=True)
p.add_argument('--output', required=True)
p.add_argument('--key', required=True)
p.add_argument('--alias', default='paperpeak')
p.add_argument('--shelf', default='https://raw.githubusercontent.com/1navarc/cravan-adventures/main/')
p.add_argument('--release-mode', action='store_true', help='Non-debuggable QA build with the supplied development key; not a Play upload.')
a = p.parse_args()
if not a.sdk: p.error('Set ANDROID_HOME or pass --sdk')
if not os.environ.get('CRAVAN_KEY_PASSWORD'): p.error('Set CRAVAN_KEY_PASSWORD privately in the environment.')
if a.platform != 'android-37.0' or a.build_tools != '36.0.0': p.error('This Gradle project pins platform android-37.0 and Build Tools 36.0.0.')
if a.release_mode and a.shelf != 'https://raw.githubusercontent.com/1navarc/cravan-adventures/main/': p.error('Release mode requires the production HTTPS shelf')
root = pathlib.Path(__file__).resolve().parents[1]
work = pathlib.Path(a.work).resolve(); work.mkdir(parents=True, exist_ok=True)
env = os.environ.copy(); env['ANDROID_HOME'] = str(pathlib.Path(a.sdk).resolve())
env.setdefault('GRADLE_USER_HOME', str(work / 'gradle'))
env.setdefault('ANDROID_USER_HOME', str(work / 'android-user'))
variant = 'qa' if a.release_mode else 'debug'
subprocess.run([str(root / 'android/gradlew'), '--no-daemon', '--no-watch-fs', '--max-workers=2',
                'assemble' + variant.capitalize(), '-PsigningKey=' + str(pathlib.Path(a.key).resolve()),
                '-PsigningAlias=' + a.alias, '-Pshelf=' + a.shelf], cwd=root / 'android', env=env, check=True)
output = pathlib.Path(a.output).resolve(); output.parent.mkdir(parents=True, exist_ok=True)
shutil.copy2(root / ('android/app/build/outputs/apk/' + variant + '/app-' + variant + '.apk'), output)
subprocess.run([str(pathlib.Path(a.sdk) / 'build-tools' / a.build_tools / 'apksigner'), 'verify', '--verbose', str(output)], check=True)
print('Built', output)
print('Paid games remain unavailable without CRAVAN_PLAY_PUBLIC_KEY and active Play products. No purchase is simulated in this APK.')
