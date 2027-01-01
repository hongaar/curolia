#!/usr/bin/env bash
# Put a label such as "staging: web" on every merged pull request that is part of a deployed
# commit. Looks at all of them, so a run that failed or was skipped is made up for by the next.
# A pull request that is no longer part of what is deployed (after a rollback) loses the label.
#
# Usage: GH_TOKEN=… GITHUB_REPOSITORY=owner/repo scripts/label-live-prs.sh <label> <deployed ref>
# Needs a clone with full history of main. DRY_RUN=1 only prints what would change.
set -euo pipefail

label=$1
api="repos/$GITHUB_REPOSITORY"

case $label in
  "staging: web") color=fbca04 description="Live on next.curolia.com" ;;
  "staging: android") color=fbca04 description="In the Android app for internal testers" ;;
  "production: web") color=0e8a16 description="Live on the public website" ;;
  "production: android") color=0e8a16 description="Released in the Android app on Google Play" ;;
  *)
    echo "Unknown label: $label" >&2
    exit 1
    ;;
esac
# With part of the history missing, older pull requests would look as if they were not deployed.
if [ "$(git rev-parse --is-shallow-repository)" = true ]; then
  echo "This needs a clone with full history." >&2
  exit 1
fi
encoded=$(jq -rn --arg label "$label" '$label | @uri')

commit=$(gh api "$api/commits/$2" --jq .sha)
git cat-file -e "$commit^{commit}" 2>/dev/null || git fetch --quiet origin "$commit"

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
git rev-list "$commit" > "$work/deployed"

page=1
while :; do
  gh api "$api/pulls?state=closed&base=main&per_page=100&page=$page" > "$work/page.json"
  LABEL=$label jq -r '.[] | select(.merged_at)
    | "\(.number) \(.merge_commit_sha) \(any(.labels[]; .name == env.LABEL))"' \
    "$work/page.json" >> "$work/merged"
  [ "$(jq length "$work/page.json")" -eq 100 ] || break
  page=$((page + 1))
done

if [ -z "${DRY_RUN:-}" ] && ! gh api "$api/labels/$encoded" --silent 2>/dev/null; then
  gh api "$api/labels" -f name="$label" -f color="$color" -f description="$description" --silent
fi

added=0
removed=0
while read -r number merge_commit labelled; do
  live=false
  if grep -qxF "$merge_commit" "$work/deployed"; then live=true; fi
  [ "$live" != "$labelled" ] || continue
  if [ "$live" = true ]; then
    echo "#$number: add $label"
    added=$((added + 1))
    [ -n "${DRY_RUN:-}" ] || gh api "$api/issues/$number/labels" -f "labels[]=$label" --silent
  else
    echo "#$number: remove $label"
    removed=$((removed + 1))
    [ -n "${DRY_RUN:-}" ] || gh api -X DELETE "$api/issues/$number/labels/$encoded" --silent
  fi
  # GitHub asks for a second between changes.
  [ -n "${DRY_RUN:-}" ] || sleep 1
done < "$work/merged"

echo "$label at ${commit:0:7}: added to $added, removed from $removed pull requests." |
  tee -a "${GITHUB_STEP_SUMMARY:-/dev/null}"
