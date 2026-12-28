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

pr=$(gh api "repos/$GITHUB_REPOSITORY/pulls?state=open&base=releases&head=${GITHUB_REPOSITORY%/*}:next-release" --jq '.[0].number // empty')

# Tests can finish out of order, so never move the release PR back.
proposed=
if git fetch --quiet origin next-release 2>/dev/null; then
  proposed=$(git show FETCH_HEAD:COMMIT)
  if [ "$commit" != "$proposed" ] && git merge-base --is-ancestor "$commit" "$proposed"; then
    echo "The release PR already includes $commit."
    exit 0
  fi
fi

# The What's new text can be edited in the PR, so keep it and only add lines for new commits.
whats_new=
since=$released
if [ -n "$pr" ] && [ -n "$proposed" ]; then
  body=$(gh api "repos/$GITHUB_REPOSITORY/pulls/$pr" --jq '.body // ""' | tr -d '\r')
  if grep -q "^### What's new" <<< "$body"; then
    whats_new=$(sed -n "/^### What's new/,/^### /{/^### /!p}" <<< "$body" | sed '/./,$!d')
    since=$proposed
  fi
fi
while read -r subject; do
  line=
  if [[ $subject =~ \(#([0-9]+)\)$ ]]; then
    line=$(gh api "repos/$GITHUB_REPOSITORY/pulls/${BASH_REMATCH[1]}" --jq '.body // ""' |
      tr -d '\r' | sed -n "s/^What's new: *//p")
  fi
  # Without a What's new line in the PR, only features are worth announcing.
  if [ -z "$line" ] && [[ $subject =~ ^feat(\([^\)]*\))?!?:\ (.*)$ ]]; then
    line=${BASH_REMATCH[2]% (#*)}
    line="${line^}."
  fi
  if [ -n "$line" ]; then whats_new+="${whats_new:+$'\n'}$line"; fi
done < <(git log --first-parent --reverse --format=%s "$since..$commit")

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
body="Merging this deploys these changes to production. It merges by itself every Monday morning; mark it as a draft to hold the release.

The text under What's new is posted in Curolia once the release is live. Edit this description to change it, or clear the text to post nothing.

### What's new

$whats_new

### All changes

${changes//@/@$'\xe2\x80\x8b'}

[All code changes]($repo_url/compare/$released...$commit)"

if [ -n "$pr" ]; then
  gh api -X PATCH "repos/$GITHUB_REPOSITORY/pulls/$pr" -f title="$title" -f body="$body" --jq .html_url
else
  gh api -X POST "repos/$GITHUB_REPOSITORY/pulls" -f base=releases -f head=next-release \
    -f title="$title" -f body="$body" --jq .html_url
fi
