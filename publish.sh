#!/bin/bash
# Publishes this app to GitHub. Needs GITHUB_TOKEN in the environment.
#   GITHUB_TOKEN=... ./publish.sh /path/to/maarad-1.0.apk
set -e
TOKEN="${GITHUB_TOKEN:?set GITHUB_TOKEN}"
OWNER=SAMEHGOBA
REPO=maarad
TAG=v1.0
APK="${1:?pass the apk path}"
BODY="$(dirname "$0")/RELEASE-1.0.md"
API=https://api.github.com
AUTH="Authorization: Bearer $TOKEN"

# 1. repo (ignore 422 when it already exists)
curl -s -o /dev/null -w 'create repo: %{http_code}\n' -X POST "$API/user/repos" \
  -H "$AUTH" -H 'Accept: application/vnd.github+json' \
  -d "{\"name\":\"$REPO\",\"private\":false,\"description\":\"معرض - برنامج خفيف لعرض الصور\"}"

# 2. release
REL=$(curl -s -X POST "$API/repos/$OWNER/$REPO/releases" \
  -H "$AUTH" -H 'Accept: application/vnd.github+json' \
  -d "$(python3 -c 'import json,sys;print(json.dumps({"tag_name":"v1.0","name":"1.0","body":open(sys.argv[1]).read()}))' "$BODY")")
echo "$REL" | head -c 300; echo
UPLOAD=$(echo "$REL" | python3 -c 'import json,sys;print(json.load(sys.stdin).get("upload_url","").split("{")[0])')
if [ -z "$UPLOAD" ]; then echo "release create failed"; exit 1; fi

# 3. asset
curl -s -o /dev/null -w 'upload apk: %{http_code}\n' -X POST "$UPLOAD?name=$(basename "$APK")" \
  -H "$AUTH" -H 'Content-Type: application/vnd.android.package-archive' \
  --data-binary "@$APK"
echo done
