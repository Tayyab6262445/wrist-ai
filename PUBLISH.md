# Publishing a new version

GitHub builds, tests, signs and releases the app by itself. Nothing needs to be installed on the PC.

## Every new version

1. Change the code.
2. Raise `versionCode` (by 1) and `versionName` in `AndroidManifest.xml`.
3. Commit with a short message that says what changed. That message becomes the update notes shown in the app.
4. Push to `main`.

The workflow in `.github/workflows/release.yml` then:

- builds the APK with `build.sh`
- checks that it is signed with the Wrist AI key (certificate SHA-256 starts with `351bad17c866`)
- runs the rule tests in `test/`
- publishes release `v<versionCode>` with `Wrist_AI.apk` attached

On the phone: Home, **Check for updates**, then **Update**. The key and settings stay.

A push that does not raise `versionCode` is only built and tested. No release is made.

Watch a build with `gh run watch`, or on the repository's Actions tab.

## The signing key

- The key is stored as two GitHub Secrets, `SIGNING_KEY_B64` and `SIGNING_KEY_PASS`. The workflow refuses to build a release without them.
- The owner's backup copy is kept outside this repository. Never commit `*.jks`, `key.pass` or the secrets.
- If the key is ever lost, phones will refuse every later update, and the app has to be installed fresh once.

## Not covered by the cloud build

The phone simulator tests in `sim/` (`all.sh`, `run.sh t84`) are not run in the cloud yet. The prayer-time comparison in `test/Extra.java` is skipped unless `/tmp/adhan.txt` is present.
