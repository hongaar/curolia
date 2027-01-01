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
import struct
import urllib.request
import zlib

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
        # Rows added in one request need the same fields, so the others name theirs as empty.
        # They would also share their time of creation, which makes the order by it a matter of chance.
        {
            "map_id": map_id,
            "title": "Rome",
            "lat": 41.9028,
            "lng": 12.4964,
            "date": "2026-03-02",
            "description": None,
            "created_at": "2026-03-10T10:00:00Z",
        },
        {
            "map_id": map_id,
            "title": "Vatican",
            "lat": 41.9029,
            "lng": 12.4534,
            "date": None,
            "description": None,
            "created_at": "2026-03-10T11:00:00Z",
        },
        {
            "map_id": map_id,
            "title": "Lisbon",
            "lat": 38.7223,
            "lng": -9.1393,
            "date": "2026-03-04",
            "description": "A **long** walk up to the castle.\n\n- Custard tarts\n- The tram",
            "created_at": "2026-03-10T12:00:00Z",
        },
    ],
)
tags = call("POST", "tags", [{"map_id": map_id, "name": "Food", "color": "#6366f1", "icon_emoji": "🍝"}])
lisbon = next(pin for pin in pins if pin["title"] == "Lisbon")
call("POST", "pin_tags", [{"pin_id": lisbon["id"], "tag_id": tags[0]["id"]}])


def picture(width, height):
    """A small PNG that fades from orange to blue, so a shown photo is easy to tell from a gap."""

    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body))

    rows = b"".join(
        b"\x00" + b"".join(bytes((255 - 255 * x // width, 140, 255 * y // height)) for x in range(width))
        for y in range(height)
    )
    header = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(rows)) + chunk(b"IEND", b"")


# A photo for Lisbon, kept where the web app keeps uploads: <map>/<pin>/<file>.
path = f"{map_id}/{lisbon['id']}/android-check.png"
upload = urllib.request.Request(
    f"{url}/storage/v1/object/pin-photos/{path}",
    method="POST",
    data=picture(160, 120),
    headers={"apikey": key, "Authorization": f"Bearer {session['access_token']}", "Content-Type": "image/png"},
)
urllib.request.urlopen(upload, timeout=30).close()
call("POST", "photos", [{"map_id": map_id, "pin_id": lisbon["id"], "storage_path": path, "width": 160, "height": 120}])
call(
    "POST",
    "pin_links",
    [{"map_id": map_id, "pin_id": lisbon["id"], "url": "https://www.example.com/tarts", "title": "Where to eat tarts"}],
)
print("Added three pins: Rome with a day, the Vatican, and Lisbon with a day, a tag, a text, a photo and a link.")
