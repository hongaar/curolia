"""Reads a screen saved by `uiautomator dump`, for android-smoke.sh.

  android-screen.py texts <screen.xml>          every text on screen
  android-screen.py has <screen.xml> <text>     exit 0 when the text is on screen
  android-screen.py point <screen.xml> <text>   "x y" of the middle of the first match;
                                                "field:2" is the second text field
"""

import re
import sys
import xml.etree.ElementTree as ET


def nodes(path):
    return list(ET.parse(path).getroot().iter("node"))


def label(node):
    return node.get("text") or node.get("content-desc") or ""


def find(path, wanted):
    if wanted.startswith("field:"):
        fields = [n for n in nodes(path) if n.get("class") == "android.widget.EditText"]
        index = int(wanted.split(":")[1]) - 1
        return fields[index] if index < len(fields) else None
    return next((n for n in nodes(path) if label(n) == wanted), None)


def main(command, path, wanted=None):
    if command == "texts":
        print("\n".join(sorted({label(n) for n in nodes(path)} - {""})) or "(none)")
        return 0
    node = find(path, wanted)
    if node is None:
        return 1
    if command == "point":
        left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
        print((left + right) // 2, (top + bottom) // 2)
    return 0


if __name__ == "__main__":
    sys.exit(main(*sys.argv[1:]))
