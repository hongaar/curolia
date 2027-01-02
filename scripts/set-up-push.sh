#!/usr/bin/env bash
# Lets a Supabase project send push notifications: gives the push-dispatch function the Firebase
# service account, and the function and the database a new secret to share. Run it after the
# migrations and functions are deployed.
#
# Without a service account it only gives a warning; notifications then stay inside the app.
#
# Usage: SUPABASE_ACCESS_TOKEN=… FIREBASE_SERVICE_ACCOUNT_JSON=… scripts/set-up-push.sh <project ref>
set -euo pipefail

ref=$1
api="https://api.supabase.com/v1/projects/$ref"

if [ -z "${FIREBASE_SERVICE_ACCOUNT_JSON:-}" ]; then
  echo "::warning::FIREBASE_SERVICE_ACCOUNT_JSON is not set, so no push notifications are sent. See Push notifications in README.md."
  exit 0
fi
if ! jq -e '.project_id and .client_email and .private_key' <<< "$FIREBASE_SERVICE_ACCOUNT_JSON" > /dev/null 2>&1; then
  echo "::error::FIREBASE_SERVICE_ACCOUNT_JSON is not the JSON key of a service account."
  exit 1
fi

PUSH_DISPATCH_SECRET=$(openssl rand -hex 32)
export PUSH_DISPATCH_SECRET
echo "::add-mask::$PUSH_DISPATCH_SECRET"

# Sends the JSON on its input; on a refusal, shows Supabase's words and not what was sent.
post() {
  local response
  response=$(curl --fail-with-body --silent --show-error \
    -X POST "$api/$1" \
    -H "Authorization: Bearer $SUPABASE_ACCESS_TOKEN" \
    -H "Content-Type: application/json" \
    --data-binary @-) || {
    jq -r '.message // empty' <<< "$response" || true
    return 1
  }
}

# Both keep their value between deploys, so a message that is sent right between these two calls
# is refused once and tried again a minute later.
jq -n '[
  {name: "PUSH_DISPATCH_SECRET", value: env.PUSH_DISPATCH_SECRET},
  {name: "FIREBASE_SERVICE_ACCOUNT_JSON", value: env.FIREBASE_SERVICE_ACCOUNT_JSON}
]' | post secrets

jq -n --arg base "https://$ref.supabase.co/functions/v1" '{query: (
  "update private.worker_config set value = case key when \u0027push_dispatch_secret\u0027 then \u0027"
  + env.PUSH_DISPATCH_SECRET + "\u0027 else \u0027" + $base
  + "\u0027 end where key in (\u0027push_dispatch_secret\u0027, \u0027plugin_sync_functions_base\u0027)"
)}' | post database/query

echo "Push notifications are on."
