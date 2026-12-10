#!/usr/bin/env bash
# Fetch the jar from the newest successful "Build" run and drop it in ~/Downloads.
set -euo pipefail

REPO="${REPO:-BHAI-DHEERAJ/auralb-fabric}"
DEST="${DEST:-$HOME/Downloads}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

run_id="$(gh run list -R "$REPO" --workflow Build --status success --limit 1 \
  --json databaseId --jq '.[0].databaseId')"

if [[ -z "$run_id" || "$run_id" == "null" ]]; then
  echo "No successful Build run found for $REPO" >&2
  exit 1
fi

gh run download "$run_id" -R "$REPO" -D "$TMP"
jar="$(find "$TMP" -maxdepth 2 -name 'auralb-*.jar' ! -name '*-sources.jar' ! -name '*-dev.jar' | head -1)"

if [[ -z "$jar" ]]; then
  echo "Run $run_id has no auralb jar" >&2
  exit 1
fi

mkdir -p "$DEST"
cp "$jar" "$DEST/$(basename "$jar")"
echo "run $run_id -> $DEST/$(basename "$jar")"
ls -lh "$DEST/$(basename "$jar")"
