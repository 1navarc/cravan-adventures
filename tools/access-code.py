#!/usr/bin/env python3
"""Make, replace or switch off the access code that opens the paid games without a purchase.

  python3 tools/access-code.py new     a new code; the old one stops working
  python3 tools/access-code.py off     no code works
  python3 tools/access-code.py check   is the record here sound, and does it fit the saved code?

The code and the private key go in a private folder outside this project (--private-dir, or CRAVAN_ACCESS_DIR,
normally ~/Documents/Cravan-Adventures-Private). They are never printed. Keep a backup of that folder: without the key,
no new code can be made until an app update.

Two files change here, and both are safe to publish:
  android/access-public-key.txt   built into the app; it can check a code but not make one
  access.txt                      a signed fingerprint of the current code; it works once it is on the main branch
"""
import argparse, base64, hashlib, hmac, os, re, secrets, subprocess, sys, tempfile
from pathlib import Path

LETTERS = '0123456789ABCDEFGHJKMNPQRSTVWXYZ'      # no I, L, O or U, so a code is easy to copy by eye
root = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
parser.add_argument('command', choices=['new', 'off', 'check'])
parser.add_argument('--private-dir', default=os.environ.get('CRAVAN_ACCESS_DIR') or str(Path.home() / 'Documents/Cravan-Adventures-Private'))
parser.add_argument('--project', default=str(root), help='for tests')
args = parser.parse_args()
root = Path(args.project).resolve()
private = Path(args.private_dir).expanduser().resolve()
if private == root or root in private.parents:
    parser.error('The private folder must be outside the project, so it can never be published.')
key, code_file, number_file = private / 'access-signing-key.pem', private / 'access-code.txt', private / 'access-serial.txt'
public_file, record_file = root / 'android/access-public-key.txt', root / 'access.txt'


def openssl(*a, data=None):
    done = subprocess.run(['openssl', *a], input=data, capture_output=True)
    if done.returncode: sys.exit('openssl failed: ' + done.stderr.decode(errors='replace').strip())
    return done.stdout


def save(path, data, secret=False):
    """All or nothing. A secret file is never readable by anyone else, even for a moment."""
    path.parent.mkdir(parents=True, exist_ok=True)
    fd, temp = tempfile.mkstemp(dir=path.parent)              # made with owner-only permission
    with os.fdopen(fd, 'wb') as f: f.write(data)
    if not secret: os.chmod(temp, 0o644)
    os.replace(temp, path)


def public_key():
    return base64.b64encode(openssl('rsa', '-in', str(key), '-pubout', '-outform', 'DER')).decode()


def fingerprint(salt, code):
    return hmac.new(salt, ('cravan-access:' + code).encode(), hashlib.sha256).hexdigest()


def serial():
    seen = [0]
    if record_file.is_file(): seen += [int(n) for n in re.findall(r'^serial (\d+)$', record_file.read_text(), re.M)]
    if number_file.is_file(): seen.append(int(number_file.read_text()))
    return max(seen)


def publish(status, code):
    salt = secrets.token_bytes(16)
    number = serial() + 1
    body = f'cravan-access 1\nserial {number}\nstatus {status}\nsalt {salt.hex()}\ncheck {fingerprint(salt, code)}\n'
    signature = openssl('dgst', '-sha256', '-sign', str(key), data=body.encode())
    save(number_file, str(number).encode(), secret=True)
    save(record_file, (body + 'signature ' + signature.hex() + '\n').encode())
    return number


if args.command == 'check':
    if not public_file.is_file() or not record_file.is_file(): sys.exit('No access code has been set up yet.')
    m = re.fullmatch(r'(cravan-access 1\nserial (\d+)\nstatus (on|off)\nsalt ([0-9a-f]{32})\ncheck ([0-9a-f]{64})\n)signature ([0-9a-f]+)\n?', record_file.read_text())
    if not m: sys.exit('access.txt is damaged.')
    with tempfile.TemporaryDirectory() as t:
        der, sig = Path(t) / 'key.der', Path(t) / 'sig'
        der.write_bytes(base64.b64decode(public_file.read_text())); sig.write_bytes(bytes.fromhex(m[6]))
        pem = Path(t) / 'key.pem'; pem.write_bytes(openssl('rsa', '-pubin', '-inform', 'DER', '-in', str(der), '-pubout'))
        openssl('dgst', '-sha256', '-verify', str(pem), '-signature', str(sig), data=m[1].encode())
    print(f'Record {m[2]} is genuine. Access codes are {m[3]}.')
    if m[3] == 'on' and code_file.is_file():
        fits = hmac.compare_digest(fingerprint(bytes.fromhex(m[4]), code_file.read_text().strip().replace('-', '')), m[5])
        print('It fits the saved code.' if fits else 'It does NOT fit the saved code.')
        if not fits: sys.exit(1)
    sys.exit()

if not key.is_file():
    if public_file.is_file():
        sys.exit(f'The signing key is missing from {private}.\nRestore it from your backup. Making another would stop codes working in the app people already have.')
    if args.command == 'off': sys.exit('No access code has been set up yet.')
    private.mkdir(parents=True, exist_ok=True); os.chmod(private, 0o700)
    save(key, openssl('genrsa', '3072'), secret=True)
if public_file.is_file() and public_file.read_text().strip() != public_key():
    sys.exit('The signing key in the private folder does not match android/access-public-key.txt. Nothing was changed.')
if not public_file.is_file(): save(public_file, (public_key() + '\n').encode())

if args.command == 'new':
    code = ''.join(secrets.choice(LETTERS) for _ in range(20))
    save(code_file, ('-'.join(code[i:i + 4] for i in range(0, 20, 4)) + '\n').encode(), secret=True)
    number = publish('on', code)
    print(f'New access code made (record {number}). It is saved in:\n  {code_file}')
    print('Open that file yourself and copy the code into Google Play Console > Sign-in details. Do not share it in a chat or commit it.')
    print('The code works once access.txt is on the main branch.')
else:
    number = publish('off', ''.join(secrets.choice(LETTERS) for _ in range(20)))
    code_file.unlink(missing_ok=True)
    print(f'Access codes are off (record {number}) once access.txt is on the main branch. Store reviewers will need a new code before the next review.')
