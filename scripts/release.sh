#!/usr/bin/env bash
# Creates release vX.Y.Z with git-flow branches: release/vX.Y.Z is branched from develop,
# merged into master and tagged vX.Y.Z; the tag is then merged into develop.
# Pushing the tag starts .github/workflows/release.yml, which publishes the GitHub release.
#
# Usage: scripts/release.sh 4.0.0
# See "Releasing" in AGENTS.md for prerequisites, manual checks and how to undo a local release.
set -euo pipefail

VERSION="$1"
TAG="v$VERSION"
RELEASE_BRANCH="release/$TAG"
TODAY=$(date +%F)
CHANGELOG=build-resources/CHANGELOG.md

cd "$(dirname "$0")/.."

if ! [[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    echo "Version must look like 4.0.0, got '$VERSION'." >&2
    exit 1
fi

# --- Checks that change nothing ---

if [ -n "$(git status --porcelain)" ]; then
    echo "Working tree is not clean." >&2
    exit 1
fi

if [ "$(git branch --show-current)" != develop ]; then
    echo "Start the release from develop." >&2
    exit 1
fi

git fetch github
if [ "$(git rev-parse develop)" != "$(git rev-parse github/develop)" ]; then
    echo "develop differs from github/develop. Pull or push first." >&2
    exit 1
fi
if [ "$(git rev-parse master)" != "$(git rev-parse github/master)" ]; then
    echo "master differs from github/master." >&2
    exit 1
fi

if git rev-parse -q --verify "refs/tags/$TAG" >/dev/null; then
    echo "Tag $TAG exists already." >&2
    exit 1
fi

if [ "$(head -n 1 "$CHANGELOG")" != "## Unreleased" ]; then
    echo "$CHANGELOG must start with '## Unreleased'." >&2
    exit 1
fi

# the bullets under "## Unreleased", used as the tag message
RELEASE_NOTES=$(awk '/^## / { headings++ } headings == 1 && !/^## /' "$CHANGELOG")
if [ -z "$(echo "$RELEASE_NOTES" | tr -d '[:space:]')" ]; then
    echo "The 'Unreleased' section of $CHANGELOG is empty." >&2
    exit 1
fi

echo "Building and testing ..."
mvn --no-transfer-progress -B clean package

# The tests call the CLI class directly. This runs the zip that users download:
# start script, shaded jar and the version in its manifest.
# Still the previous version here; the bump follows after all checks passed.
ZIP_NAME=$(basename target/neo2rdf-*.zip .zip)
PACKAGED_VERSION=${ZIP_NAME#neo2rdf-}
SMOKE_DIR=$(mktemp -d)
unzip -q "target/$ZIP_NAME.zip" -d "$SMOKE_DIR"
PRINTED_VERSION=$("$SMOKE_DIR/$ZIP_NAME/neo2rdf.sh" --version)
rm -rf "$SMOKE_DIR"
if [ "$PRINTED_VERSION" != "$PACKAGED_VERSION" ]; then
    echo "Packaged neo2rdf.sh printed '$PRINTED_VERSION', expected '$PACKAGED_VERSION'." >&2
    exit 1
fi

# --- Release ---

git checkout -b "$RELEASE_BRANCH" develop

sed -i "s|<revision>[0-9.]*\${sha1}|<revision>$VERSION\${sha1}|" pom.xml
sed -i "1s|.*|## $VERSION ($TODAY)|" "$CHANGELOG"
git add pom.xml "$CHANGELOG"
git commit -m "chore(release): $TAG"

# GIT_MERGE_AUTOEDIT=no keeps git from opening an editor for the merge messages.
git checkout master
GIT_MERGE_AUTOEDIT=no git merge --no-ff "$RELEASE_BRANCH"
git tag -a "$TAG" -m "$RELEASE_NOTES"

git checkout develop
GIT_MERGE_AUTOEDIT=no git merge --no-ff "$TAG"
git branch -d "$RELEASE_BRANCH"

echo
git log --oneline --graph -6 develop master
echo
echo "Next step: git push github master develop $TAG"
read -rp "Push now? [y/N]: " CONFIRM
if [ "$CONFIRM" = y ]; then
    git push github master develop "$TAG"
else
    echo "Nothing pushed. Run the command above when ready."
fi
