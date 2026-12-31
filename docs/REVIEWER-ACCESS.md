# Access codes for store reviewers

Google Play reviewers must be able to open paid content without paying. Promo codes for one-time products work once each, and license testers must be named accounts, so the app has an access code.

- **Have an access code?** is at the bottom of the library for everyone. The app never tries to work out who is a reviewer.
- A current code opens Moon Rescue and Paper Peak, exactly as customers get them. It does not create, change or replace a purchase.
- The code is not in the app, in this project or on the shelf. `access.txt` holds a signed fingerprint of it.
- The app checks a code when it is entered, then when the app is opened or returned to (at most every 10 minutes). Without internet a pass works for 7 days after its last check, then pauses until the next one.
- Anyone who has the code can use it until it is replaced, so treat it as private.

## Making, replacing or ending a code

```sh
python3 tools/access-code.py new      # a new code; the old one ends
python3 tools/access-code.py off      # no code works
python3 tools/access-code.py check
```

The code and signing key are saved in `~/Documents/Cravan-Adventures-Private`, outside this project, and are not printed. **Back that folder up.** A change takes effect once `access.txt` is on `main`, usually within about five minutes. After making a new code, update Play Console the same day: Google needs a working code at all times.

The first `new` also makes `android/access-public-key.txt`. Commit it: the release build stops without it, and changing it later needs an app update.

## Play Console > Sign-in details

Answer that part of the app is restricted, then paste this with the real code in step 4 (468 characters):

```
No account or sign-in is needed. Moon Rescue and Paper Peak are normally one-time purchases. To open them free:
1. Open the app online. If asked about Golden Crane, choose either answer.
2. Scroll to the bottom of the library.
3. Tap "Have an access code?"
4. Enter: XXXX-XXXX-XXXX-XXXX-XXXX
5. Tap "Open games", then Download and Play on each game.
Golden Crane is free. All games are the full versions. The code is reusable, has no end date and works in any country.
```

## Limits

Game files are public on GitHub, so payment is enforced by the app and not by the download address. This was already so, and access codes do not change it.
