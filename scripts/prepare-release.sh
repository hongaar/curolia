#!/usr/bin/env bash
# Open or refresh the release PR (next-release → releases) so it proposes COMMIT.
#
# The releases branch holds no app code, only which commit is in production
# (COMMIT) and what each release contained (RELEASES.md). See Releases in README.md.
#
# Usage: GH_TOKEN=… GITHUB_REPOSITORY=owner/repo scripts/prepare-release.sh <commit>
# Needs a clone with full history of main.
set -euo pipefail

commit=$1
repo_url="https://github.com/$GITHUB_REPOSITORY"

git fetch --quiet origin releases
released=$(git show FETCH_HEAD:COMMIT)
tree=$(mktemp -d)
git worktree add --quiet --force -B next-release "$tree" FETCH_HEAD

if git merge-base --is-ancestor "$commit" "$released"; then
  echo "$commit is already released."
  exit 0
fi

# Tests can finish out of order, so never move the release PR back.
if git fetch --quiet origin next-release 2>/dev/null; then
  proposed=$(git show FETCH_HEAD:COMMIT)
  if [ "$commit" != "$proposed" ] && git merge-base --is-ancestor "$commit" "$proposed"; then
    echo "The release PR already includes $commit."
    exit 0
  fi
fi

changes=$(git log --first-parent --format='- %s' "$released..$commit")
count=$(git rev-list --first-parent --count "$released..$commit")
title="Release: $count change$([ "$count" = 1 ] || echo s)"

{
  echo "# Releases"
  echo
  echo "## [${commit:0:7}]($repo_url/commit/$commit)"
  echo
  echo "$changes"
  tail -n +2 "$tree/RELEASES.md"
} > "$tree/RELEASES.new"
mv "$tree/RELEASES.new" "$tree/RELEASES.md"
echo "$commit" > "$tree/COMMIT"

git -C "$tree" add COMMIT RELEASES.md
git -C "$tree" \
  -c user.name="github-actions[bot]" \
  -c user.email="41898282+github-actions[bot]@users.noreply.github.com" \
  commit --quiet --no-verify -m "$title"
git -C "$tree" push --quiet --force origin next-release

# The zero-width space keeps package names like @babel/core from mentioning people.
body="Merging this deploys these changes to production. It merges by itself every morning; mark it as a draft to hold the release.

${changes//@/@$'\xe2\x80\x8b'}

[All code changes]($repo_url/compare/$released...$commit)"

pr=$(gh api "repos/$GITHUB_REPOSITORY/pulls?state=open&base=releases&head=${GITHUB_REPOSITORY%/*}:next-release" --jq '.[0].number // empty')
if [ -n "$pr" ]; then
  gh api -X PATCH "repos/$GITHUB_REPOSITORY/pulls/$pr" -f title="$title" -f body="$body" --jq .html_url
else
  gh api -X POST "repos/$GITHUB_REPOSITORY/pulls" -f base=releases -f head=next-release \
    -f title="$title" -f body="$body" --jq .html_url
fi
