"""Adds two pins to the signed-in test account's map, for android-smoke.sh.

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
        },
    )
    with urllib.request.urlopen(request, timeout=30) as response:
        text = response.read().decode()
        return json.loads(text) if text else None


maps = call("GET", f"maps?select=id&created_by_user_id=eq.{session['user']['id']}&limit=1")
call(
    "POST",
    "pins",
    [
        {"map_id": maps[0]["id"], "title": "Rome", "lat": 41.9028, "lng": 12.4964},
        {"map_id": maps[0]["id"], "title": "Lisbon", "lat": 38.7223, "lng": -9.1393},
    ],
)
print("Added two pins, Rome and Lisbon.")
