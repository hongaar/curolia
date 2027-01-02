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

# Propose one line for What's new: the most important change, and "& more…" when there are others.
# `Highlight: …` in a PR's description marks it, and the newest one wins. Without one it is the
# `What's new: …` line of the largest feature, then of the largest other change, then the title
# of the largest feature.
commits=$(git log --first-parent --reverse --format='%H %s' "$released..$commit" |
  while read -r hash subject; do
    [[ $subject =~ \(#([0-9]+)\)$ ]] || continue
    number=${BASH_REMATCH[1]}
    size=$(git diff --numstat "$hash^" "$hash" -- . ':!*package-lock.json' |
      awk '{n += $1 + $2} END {print n + 0}')
    jq -n --argjson number "$number" --argjson size "$size" --arg subject "$subject" \
      '{$number, $size, $subject}'
  done | jq -s .)
# Read the descriptions in pages, because one request for each PR can hit the hourly limit.
prs='[]'
page=1
oldest=$(jq 'map(.number) | min // empty' <<< "$commits")
while [ -n "$oldest" ]; do
  batch=$(gh api "repos/$GITHUB_REPOSITORY/pulls?state=closed&base=main&sort=created&direction=desc&per_page=100&page=$page" \
    --jq 'map({number, body: (.body // "")})')
  prs=$(jq -s 'add' <<< "$prs$batch")
  if jq -e --argjson oldest "$oldest" 'length < 100 or .[-1].number <= $oldest' <<< "$batch" > /dev/null; then
    break
  fi
  page=$((page + 1))
done
whats_new=$(jq -rn --slurpfile commits <(echo "$commits") --slurpfile prs <(echo "$prs") '
  def line($name): [match("(?m)^" + $name + ": *(\\S[^\\r\\n]*)").captures[0].string][0];
  ($prs[0] | map({key: "\(.number)", value: .body}) | from_entries) as $bodies
  | [$commits[0] | to_entries[] | .key as $order | .value
      | ($bodies["\(.number)"] // "") as $body
      | (.subject | test("^feat(\\([^)]*\\))?!?: ")) as $feature
      | ($body | line("Highlight")) as $highlight
      | ($body | line("What\u0027s new")) as $line
      | if $highlight then {rank: [3, $order], text: $highlight}
        elif $line then {rank: [(if $feature then 2 else 1 end), .size], text: $line}
        elif $feature then
          {rank: [0, .size],
           text: (.subject | sub("^[^:]*: "; "") | sub(" \\(#\\d+\\)$"; "") | (.[:1] | ascii_upcase) + .[1:] + ".")}
        else empty end]
  | sort_by(.rank)
  | if length == 0 then "" else .[-1].text + (if length > 1 then "\n& more…" else "" end) end')

# The text can be edited in the PR. The checksum in the description is of the text this script
# proposed, so text that no longer matches it was edited (or cleared) and stays as it is.
checksum=$(sha256sum <<< "$whats_new" | cut -d' ' -f1)
if [ -n "$pr" ]; then
  body=$(gh api "repos/$GITHUB_REPOSITORY/pulls/$pr" --jq '.body // ""' | tr -d '\r')
  current=$(sed -n "/^### What's new/,/^### /{/^### /!p}" <<< "$body" | sed '/./,$!d')
  previous=$(sed -n 's/^<!-- proposed-whats-new: \([0-9a-f]*\) -->$/\1/p' <<< "$body")
  if [ "$(sha256sum <<< "$current" | cut -d' ' -f1)" != "$previous" ]; then
    whats_new=$current
    checksum=$previous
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
body="Merging this deploys these changes to production. It merges by itself every Monday morning; mark it as a draft to hold the release.

The text under What's new is posted in Curolia once the release is live. Edit this description to change it, or clear the text to post nothing.

### What's new

$whats_new

### All changes

<details>
<summary>${title#Release: }</summary>

${changes//@/@$'\xe2\x80\x8b'}

</details>

[All code changes]($repo_url/compare/$released...$commit)

<!-- proposed-whats-new: $checksum -->"

if [ -n "$pr" ]; then
  gh api -X PATCH "repos/$GITHUB_REPOSITORY/pulls/$pr" -f title="$title" -f body="$body" --jq .html_url
else
  gh api -X POST "repos/$GITHUB_REPOSITORY/pulls" -f base=releases -f head=next-release \
    -f title="$title" -f body="$body" --jq .html_url
fi
