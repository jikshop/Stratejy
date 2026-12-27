#!/usr/bin/env bash
set -Eeuo pipefail

# Safe forward update for an existing isolated cleanroom-release branch.
# Never changes main, never force-pushes, and never creates a GitHub Release.
REPO='jikshop/Stratejy'
BRANCH='cleanroom-release'
WORKFLOW='android-signed-release.yml'
ARTIFACT=''
ARCHIVE_INPUT="${1:-}"

if [[ -z "$ARCHIVE_INPUT" || ! -f "$ARCHIVE_INPUT" ]]; then
  echo 'ERROR: pass the reviewed source archive as the first argument.' >&2
  exit 10
fi
ARCHIVE="$(cd "$(dirname "$ARCHIVE_INPUT")" && pwd)/$(basename "$ARCHIVE_INPUT")"
for command_name in gh git tar sha256sum; do
  command -v "$command_name" >/dev/null || {
    echo "ERROR: required command not found: $command_name" >&2
    exit 11
  }
done

gh auth status
gh auth setup-git
TMP="$(mktemp -d "${TMPDIR:-/tmp}/rahbord-cleanroom-git.XXXXXX")"
cleanup() { if [[ -n "${TMP:-}" && -d "$TMP" ]]; then rm -rf -- "$TMP"; fi; }
trap cleanup EXIT

gh repo clone "$REPO" "$TMP/repo"
cd "$TMP/repo"
git fetch origin "refs/heads/$BRANCH:refs/remotes/origin/$BRANCH"
REMOTE_BRANCH="$(git ls-remote --heads origin "refs/heads/$BRANCH")"
if [[ -z "$REMOTE_BRANCH" ]]; then
  echo "ERROR: expected existing isolated branch '$BRANCH' was not found; refusing to create or alter another branch." >&2
  exit 20
fi

git switch -c "$BRANCH" --track "origin/$BRANCH"
if [[ -n "$(git status --porcelain)" ]]; then
  echo 'ERROR: cloned branch is not clean; refusing to modify it.' >&2
  exit 21
fi
PREVIOUS_RUN_ID="$(gh run list --repo "$REPO" --workflow "$WORKFLOW" --branch "$BRANCH" --limit 1 --json databaseId --jq '.[0].databaseId // empty' 2>/dev/null || true)"
# Apply the reviewed archive on top of the existing isolated branch.
# This is a normal forward commit; main and all other refs remain untouched.
# Never extract repository metadata from a source archive over the live clone.
# The archive is a source snapshot only; this script owns the destination .git.
tar --exclude='./.git' --exclude='.git' --exclude='*/.git' \
  -xzf "$ARCHIVE" --strip-components=1 -C .
VERSION="$(node -p "require('./package.json').version")"
[[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || {
  echo 'ERROR: package.json version is not a stable semantic version.' >&2
  exit 23
}
ARTIFACT="daftarche-rahbord-v${VERSION}-signed"
# Keep lockfile root metadata aligned with package.json without changing the
# resolved dependency graph. This allows npm ci to validate the existing lock.
if [[ -s package-lock.json ]]; then
  node <<'NODE'
const fs = require('fs');
const pkg = JSON.parse(fs.readFileSync('package.json', 'utf8'));
const lock = JSON.parse(fs.readFileSync('package-lock.json', 'utf8'));
if (lock.name !== pkg.name || !lock.packages || !lock.packages['']) {
  throw new Error('Existing package-lock.json has an unexpected root structure; refusing to rewrite it.');
}
lock.name = pkg.name;
lock.version = pkg.version;
lock.packages[''].name = pkg.name;
lock.packages[''].version = pkg.version;
fs.writeFileSync('package-lock.json', JSON.stringify(lock, null, 2) + '\n');
NODE
fi
git add -A
git diff --cached --check
if git diff --cached --quiet; then
  echo 'ERROR: archive produced no changes; refusing an empty commit.' >&2
  exit 22
fi

GH_LOGIN="$(gh api user --jq '.login')"
GH_ID="$(gh api user --jq '.id')"
git config user.name "$GH_LOGIN"
git config user.email "${GH_ID}+${GH_LOGIN}@users.noreply.github.com"
git commit -m "Finalize verified backup and responsive roadmap (${VERSION})"
git push origin "$BRANCH"

wait_for_latest_run() {
  local previous_id="${1:-}"
  local found=''
  for attempt in $(seq 1 60); do
    found="$(gh run list --repo "$REPO" --workflow "$WORKFLOW" --branch "$BRANCH" --limit 1 --json databaseId --jq '.[0].databaseId // empty' 2>/dev/null || true)"
    if [[ -n "$found" && "$found" != "$previous_id" ]]; then
      printf '%s' "$found"
      return 0
    fi
    sleep 5
  done
  return 1
}

watch_run() {
  local run_id="$1"
  echo "Watching workflow run $run_id"
  if ! gh run watch "$run_id" --repo "$REPO" --exit-status; then
    echo 'ERROR: GitHub Actions build or signing failed. Failed-step logs follow:' >&2
    gh run view "$run_id" --repo "$REPO" --log-failed || true
    return 1
  fi
}

FIRST_RUN_ID="$(wait_for_latest_run "$PREVIOUS_RUN_ID")" || {
  echo 'ERROR: initial workflow run did not appear within five minutes.' >&2
  exit 30
}
watch_run "$FIRST_RUN_ID"

# Bootstrap a real npm lockfile from the exact dependency resolution used by
# the first CI build, commit it to the isolated branch, and require a second
# build using npm ci before accepting/downloading the APK.
BOOTSTRAP_DIR="$TMP/bootstrap-artifact"
mkdir "$BOOTSTRAP_DIR"
gh run download "$FIRST_RUN_ID" --repo "$REPO" \
  --name "$ARTIFACT" --dir "$BOOTSTRAP_DIR"
GENERATED_LOCK="$BOOTSTRAP_DIR/package-lock.generated.json"
[[ -s "$GENERATED_LOCK" ]] || {
  echo 'ERROR: bootstrap build did not provide a generated npm lockfile.' >&2
  exit 32
}

if [[ ! -s "$TMP/repo/package-lock.json" ]]; then
  cp "$GENERATED_LOCK" "$TMP/repo/package-lock.json"
  git -C "$TMP/repo" add package-lock.json
  git -C "$TMP/repo" diff --cached --check
  git -C "$TMP/repo" commit -m 'Lock exact npm dependency graph for Android build'
  git -C "$TMP/repo" push origin "$BRANCH"
  FINAL_RUN_ID="$(wait_for_latest_run "$FIRST_RUN_ID")" || {
    echo 'ERROR: reproducible second workflow run did not appear within five minutes.' >&2
    exit 33
  }
  watch_run "$FINAL_RUN_ID"
else
  FINAL_RUN_ID="$FIRST_RUN_ID"
fi

DOWNLOAD_ROOT='/storage/emulated/0/Download'
[[ -d "$DOWNLOAD_ROOT" && -w "$DOWNLOAD_ROOT" ]] || {
  echo "ERROR: Android Downloads directory is not writable: $DOWNLOAD_ROOT" >&2
  exit 40
}
DOWNLOAD_DIR="$DOWNLOAD_ROOT/daftarche_rahbord_v${VERSION}_signed_run_${FINAL_RUN_ID}"
mkdir "$DOWNLOAD_DIR"
gh run download "$FINAL_RUN_ID" --repo "$REPO" \
  --name "$ARTIFACT" --dir "$DOWNLOAD_DIR"
APK="$(find "$DOWNLOAD_DIR" -maxdepth 1 -type f -name '*.apk' -print -quit)"
[[ -n "$APK" && -s "$APK" ]] || {
  echo 'ERROR: signed APK was not found in the final downloaded artifact.' >&2
  exit 41
}
[[ -s "$DOWNLOAD_DIR/package-lock.generated.json" ]] || {
  echo 'ERROR: final artifact is missing its dependency lockfile provenance.' >&2
  exit 42
}
[[ -s "$DOWNLOAD_DIR/signature-report.txt" && -s "$DOWNLOAD_DIR/SHA256SUMS.txt" ]] || {
  echo 'ERROR: final artifact is missing signature or checksum reports.' >&2
  exit 43
}
(
  cd "$DOWNLOAD_DIR"
  sha256sum -c SHA256SUMS.txt
)
CERT_LINE="$(grep -F 'Signer #1 certificate SHA-256 digest:' "$DOWNLOAD_DIR/signature-report.txt" | head -n 1)"
ACTUAL_CERT="$(printf '%s\n' "$CERT_LINE" | awk -F': ' '{gsub(":", "", $2); print tolower($2)}')"
EXPECTED_CERT='a2f9a64d3e8ce22d169cfff3db3073ac24938033cadf6873813caf6e0716e43d'
[[ -n "$ACTUAL_CERT" && "$ACTUAL_CERT" == "$EXPECTED_CERT" ]] || {
  echo 'ERROR: downloaded signature report does not match the previous release certificate.' >&2
  exit 44
}

echo
echo 'FINAL SIGNED APK DOWNLOADED; NOT INSTALLED.'
echo "Final workflow run: $FINAL_RUN_ID"
echo "APK: $APK"
echo "Certificate SHA-256: $ACTUAL_CERT"
sha256sum "$APK"
echo "Reports and generated lockfile: $DOWNLOAD_DIR"
echo 'Do not uninstall the previous app before testing this APK as an upgrade.'
