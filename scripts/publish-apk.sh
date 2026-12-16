#!/usr/bin/env bash
# Builds the debug APK and writes Enclave.apk + version.json into a checkout of the `apk` branch.
# Usage: scripts/publish-apk.sh <path-to-apk-branch-checkout> ["release notes"]
# The in-app updater reads version.json from that branch. versionCode is the commit count of HEAD,
# so commit first. Updates install only if this APK is signed with the same key as the installed one.
set -euo pipefail
dest=${1:?path to apk branch checkout}
notes=${2:-}
root=$(cd "$(dirname "$0")/.." && pwd)
cd "$root"
[ -z "$(git status --porcelain)" ] || { echo "Commit your changes first" >&2; exit 1; }
./gradlew -q assembleGithubDebug
apk=app/build/outputs/apk/github/debug/app-github-debug.apk
code=$(git rev-list --count HEAD)
commit=$(git rev-parse --short=7 HEAD)
cp "$apk" "$dest/Enclave.apk"
# A file per version, so a cached old file can never be paired with a new version.json. Keep the last 3.
cp "$apk" "$dest/Enclave-$code.apk"
ls "$dest"/Enclave-*.apk | sort -t- -k2 -n | head -n -3 | xargs -r rm -f
python3 - "$dest/version.json" "$code" "$commit" "$(sha256sum "$apk" | cut -d' ' -f1)" "$(stat -c%s "$apk")" "$notes" <<'PY'
import json, sys
out, code, commit, sha, size, notes = sys.argv[1:]
json.dump({"versionCode": int(code), "versionName": f"0.2.{code}", "commit": commit,
           "sha256": sha, "size": int(size), "notes": notes, "apk": f"Enclave-{code}.apk"}, open(out, "w"), indent=2)
PY
echo "Wrote $dest/Enclave.apk and version.json (0.2.$code, $commit)"
