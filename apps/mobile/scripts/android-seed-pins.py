"""Adds a few pins to the signed-in test account's map, for android-smoke.sh.

Reads the app's session (the contents of shared_prefs/session.xml) on standard input and calls
Supabase's REST API as that account.

  adb shell run-as com.curolia.app cat shared_prefs/session.xml | android-seed-pins.py
"""

import html
import json
import os
import re
import sys
import urllib.request

url = os.environ["VITE_SUPABASE_URL"]
key = os.environ["VITE_SUPABASE_PUBLISHABLE_KEY"]
stored = re.search(r"<string name=\"supabase\">(.*?)</string>", sys.stdin.read(), re.S)
session = json.loads(html.unescape(stored.group(1)))


def call(method, path, body=None):
    request = urllib.request.Request(
        f"{url}/rest/v1/{path}",
        method=method,
        data=None if body is None else json.dumps(body).encode(),
        headers={
            "apikey": key,
            "Authorization": f"Bearer {session['access_token']}",
            "Content-Type": "application/json",
            "Prefer": "return=representation",
        },
    )
    with urllib.request.urlopen(request, timeout=30) as response:
        text = response.read().decode()
        return json.loads(text) if text else None


maps = call("GET", f"maps?select=id&created_by_user_id=eq.{session['user']['id']}&limit=1")
map_id = maps[0]["id"]
# Rome and the Vatican are close enough to be drawn as one marker with a "2" until zoomed in.
pins = call(
    "POST",
    "pins",
    [
        {"map_id": map_id, "title": "Rome", "lat": 41.9028, "lng": 12.4964},
        {"map_id": map_id, "title": "Vatican", "lat": 41.9029, "lng": 12.4534},
        {"map_id": map_id, "title": "Lisbon", "lat": 38.7223, "lng": -9.1393},
    ],
)
tags = call("POST", "tags", [{"map_id": map_id, "name": "Food", "color": "#6366f1", "icon_emoji": "🍝"}])
lisbon = next(pin for pin in pins if pin["title"] == "Lisbon")
call("POST", "pin_tags", [{"pin_id": lisbon["id"], "tag_id": tags[0]["id"]}])
print("Added three pins: Rome and the Vatican, and Lisbon with a tag.")
