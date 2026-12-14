#!/usr/bin/env bash
# Fetch the jar from the newest successful "Build" run and drop it in ~/Downloads.
set -euo pipefail

REPO="${REPO:-BHAI-DHEERAJ/auralb-fabric}"
DEST="${DEST:-$HOME/Downloads}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

# Take the newest run that finished green. The --status filter can skip a run that has
# just finished, so the conclusion is checked here instead.
run_id="$(gh run list -R "$REPO" --workflow Build --limit 8 \
  --json databaseId,conclusion \
  --jq '[.[] | select(.conclusion == "success")][0].databaseId')"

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

MODS="${MODS:-$HOME/.sklauncher/instances/fabric-26-3/mods}"
name="$(basename "$jar")"

mkdir -p "$DEST"
cp "$jar" "$DEST/$name"
echo "run $run_id -> $DEST/$name"

# Install with a temp file and a rename, never by writing over the live jar.
# A running game keeps the old file open, so it keeps working until it restarts.
if [[ "${1:-}" == "--mods" ]]; then
  mkdir -p "$MODS"
  cp "$jar" "$MODS/.$name.tmp"
  mv -f "$MODS/.$name.tmp" "$MODS/$name"
  echo "installed -> $MODS/$name"
fi

ls -lh "$DEST/$name"
