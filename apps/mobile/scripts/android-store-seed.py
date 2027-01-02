"""Makes a new account with an example map, for the pictures of the store listing.

  STORE_EMAIL=… STORE_PASSWORD=… android-store-seed.py <directory with the photos>

android-store-shots.sh chooses the address and the password and signs in with them. Only for the staging database: every run leaves an account behind. The example is the trip the
website's pictures show, so the store and the site tell the same story.
"""

import json
import os
import struct
import sys
import urllib.request

url = os.environ["VITE_SUPABASE_URL"]
key = os.environ["VITE_SUPABASE_PUBLISHABLE_KEY"]
photos_dir = sys.argv[1]


def send(method, path, body=None, token=None, content_type="application/json", prefer="return=representation"):
    data = body if isinstance(body, bytes) or body is None else json.dumps(body).encode()
    request = urllib.request.Request(
        f"{url}/{path}",
        method=method,
        data=data,
        headers={
            "apikey": key,
            "Authorization": f"Bearer {token or key}",
            "Content-Type": content_type,
            "Prefer": prefer,
        },
    )
    with urllib.request.urlopen(request, timeout=60) as response:
        text = response.read().decode()
        return json.loads(text) if text else None


session = send(
    "POST", "auth/v1/signup", {"email": os.environ["STORE_EMAIL"], "password": os.environ["STORE_PASSWORD"]}
)
token = session["access_token"]
user = session["user"]["id"]


def call(method, path, body=None):
    return send(method, f"rest/v1/{path}", body, token)


def jpeg_size(data):
    """Width and height of a JPEG, read from its first frame header."""
    at = 2
    while at < len(data):
        marker, length = struct.unpack(">HH", data[at : at + 4])
        if 0xFFC0 <= marker <= 0xFFCF and marker not in (0xFFC4, 0xFFC8, 0xFFCC):
            height, width = struct.unpack(">HH", data[at + 5 : at + 9])
            return width, height
        at += 2 + length
    raise ValueError("Not a JPEG with a frame header.")


# Without the welcome tour, which would lie over the map.
call(
    "PATCH",
    f"profiles?id=eq.{user}",
    {"display_name": "Noor Visser", "bio": "Slow roads, cold lakes and a camper.", "onboarding_completed": True},
)

# A new account starts with one map, which becomes the trip.
trip = call("GET", f"maps?select=id&created_by_user_id=eq.{user}&limit=1")[0]["id"]
call(
    "PATCH",
    f"maps?id=eq.{trip}",
    {
        "name": "South Island",
        "icon_emoji": "🚐",
        "description": "Nine days down the west coast of New Zealand, from lupins to glaciers.",
        "show_pin_route": True,
    },
)
# The other maps only have to be in the list of maps.
for name, icon in [("Places to eat", "🍝"), ("Weekend hikes", "🥾"), ("Bali and Komodo", "🌴")]:
    other = call(
        "POST",
        "maps",
        {"name": name, "created_by_user_id": user, "icon_emoji": icon, "style": "street", "show_pin_route": False},
    )[0]
    # A new member may not read their own row back in the same request.
    send(
        "POST",
        "rest/v1/map_members",
        {"map_id": other["id"], "user_id": user, "role": "owner"},
        token,
        prefer="return=minimal",
    )

# A few plugins that need no account elsewhere, so that the list of plugins shows some in use.
for plugin in ("comments", "directions", "open-meteo", "reactions"):
    call(
        "POST",
        "user_plugins",
        {"user_id": user, "plugin_type_id": plugin, "enabled": True, "config": {}, "status": "pending"},
    )

tags = {
    tag["name"]: tag["id"]
    for tag in call(
        "POST",
        "tags",
        [
            {"map_id": trip, "name": "Viewpoints", "color": "#3b6fd9", "icon_emoji": "🏔️"},
            {"map_id": trip, "name": "Campsites", "color": "#2e8b62", "icon_emoji": "⛺"},
            {"map_id": trip, "name": "Walks", "color": "#7b52c7", "icon_emoji": "🥾"},
            {"map_id": trip, "name": "Wildlife", "color": "#e0662a", "icon_emoji": "🦜"},
        ],
    )
}

# Title, latitude, longitude, day, tag, text and photos, the first of which is the cover.
stops = [
    (
        "Lupins at Lake Tekapo",
        -44.0047,
        170.4771,
        "2025-11-08",
        "Viewpoints",
        "First stop with the camper and the whole shore is purple. We stayed until the light was gone.",
        ["lupins", "beach-flowers"],
    ),
    (
        "Pebble beach, Lake Pukaki",
        -44.1700,
        170.1350,
        "2025-11-09",
        "Walks",
        "The water is milky blue from the glaciers. Cold feet, warm coffee.",
        ["pebbles", "lake-sunset"],
    ),
    (
        "Still morning at Lake Hāwea",
        -44.6000,
        169.2700,
        "2025-11-10",
        "Campsites",
        "Not a breath of wind. Breakfast outside with the hills upside down in the lake.",
        ["mirror-lake", "cloud-valley"],
    ),
    (
        "Fox Glacier valley",
        -43.4950,
        170.0500,
        "2025-11-11",
        "Viewpoints",
        "Snow on the tops and a river that changes its bed every year.\n\n- Park at the end of the valley road\n- The lookout is twenty minutes on foot",
        ["glacier-valley", "river-valley"],
    ),
    (
        "Lake Matheson",
        -43.4414,
        169.9658,
        "2025-11-12",
        "Walks",
        "An easy loop through the bush. On a clear day both big peaks show in the water.",
        ["lake-matheson"],
    ),
    (
        "Hokitika Gorge",
        -42.9556,
        171.0167,
        "2025-11-14",
        "Viewpoints",
        "The water really is this blue. Go early, the swing bridge is **yours until nine**.\n\nWe walked the whole loop and had lunch on the rocks below the second bridge.",
        ["hokitika-gorge", "fern", "lake-matheson"],
    ),
    (
        "A kea at Arthur's Pass",
        -42.9400,
        171.5620,
        "2025-11-15",
        "Wildlife",
        "It went straight for the rubber on the wipers. Clever, and not shy at all.",
        ["kea"],
    ),
    (
        "Last night by the lake",
        -43.1030,
        171.7800,
        "2025-11-16",
        "Campsites",
        "A free spot at Lake Pearson, a fire on the shore and nobody else around.",
        ["lake-sunset"],
    ),
]

for number, (title, lat, lng, day, tag, text, pictures) in enumerate(stops):
    pin = call(
        "POST",
        "pins",
        {
            "map_id": trip,
            "title": title,
            "lat": lat,
            "lng": lng,
            "date": day,
            "description": text,
            # In the order of the trip, for the views that sort by when a pin was made.
            "created_at": f"{day}T{10 + number}:00:00Z",
        },
    )[0]
    call("POST", "pin_tags", {"pin_id": pin["id"], "tag_id": tags[tag]})
    for order, name in enumerate(pictures):
        with open(os.path.join(photos_dir, f"{name}.jpg"), "rb") as file:
            data = file.read()
        width, height = jpeg_size(data)
        # Where the web app keeps uploads: <map>/<pin>/<file>.
        path = f"{trip}/{pin['id']}/{name}.jpg"
        send("POST", f"storage/v1/object/pin-photos/{path}", data, token, "image/jpeg")
        call(
            "POST",
            "photos",
            {
                "map_id": trip,
                "pin_id": pin["id"],
                "storage_path": path,
                "width": width,
                "height": height,
                "sort_order": order,
                "is_cover": order == 0,
            },
        )

print(f"Made the example map with {len(stops)} pins.")
