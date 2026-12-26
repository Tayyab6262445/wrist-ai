# Publishing with Claude Code

Open this folder in Claude Code and say: **Follow PUBLISH.md.** It needs Git and the GitHub CLI (`gh`), signed in with `gh auth login`.

## First time

`Wrist_AI.apk` is in this folder but ignored by Git. It goes into the release, not the code.

1. Check that `git status --ignored` lists `*.apk`, `*.jks` and `key.pass` as ignored. Never commit them.
2. Create the repository and push. It must be public, because the app downloads updates without a login:

       git init -b main
       git add -A
       git commit -m "Wrist AI 7.1"
       gh repo create wrist-ai --public --source . --push

3. Publish the release. The tag must be `v` plus the `versionCode` in `AndroidManifest.xml`:

       gh release create v14 Wrist_AI.apk --title "Wrist AI 7.1" --notes "Update button on the Home tab"

4. On the phone: More tab, Updates, enter `YOUR_NAME/wrist-ai`. Then Home, Check for updates.

## Every later version

1. Raise `versionCode` and `versionName` in `AndroidManifest.xml`.
2. Build it, signed with the original key. Put `Wrist_AI_signing_key.jks` here as `key.jks`, and its password in a file called `key.pass`. If `key.jks` is missing, `build.sh` makes a new key and phones will refuse the update.
3. Check the signature: `apksigner verify --print-certs Wrist_AI.apk` must show SHA-256 starting with `c663c7bfbf47`.
4. Commit and push, then `gh release create vNN Wrist_AI.apk` with short notes. The app shows them on its update card.
