"""Reads a screen saved by `uiautomator dump`, for android-smoke.sh.

  android-screen.py texts <screen.xml>          every text on screen
  android-screen.py has <screen.xml> <text>     exit 0 when the text is on screen
  android-screen.py point <screen.xml> <text>   "x y" of the middle of the first match;
                                                "field:2" is the second text field
A text that starts with "native:" only matches outside the web view, on a native screen;
"native:field:1" is the first text field there.
A text that ends with "*" matches everything that starts with what is before it.
"""

import re
import sys
import xml.etree.ElementTree as ET


def nodes(path, native=False):
    """Everything on screen; with native, only what is drawn outside the web view."""
    found = []

    def walk(node, in_web_view):
        in_web_view = in_web_view or node.get("class") == "android.webkit.WebView"
        if node.tag == "node" and not (native and in_web_view):
            found.append(node)
        for child in node:
            walk(child, in_web_view)

    walk(ET.parse(path).getroot(), False)
    return found


def label(node):
    return node.get("text") or node.get("content-desc") or ""


def called(node, matches):
    """Whether the node's text or its description, which a button can both have, matches."""
    return any(matches(name) for name in (node.get("text"), node.get("content-desc")) if name)


def find(path, wanted):
    native = wanted.startswith("native:")
    wanted = wanted.removeprefix("native:")
    if wanted.startswith("field:"):
        fields = [n for n in nodes(path, native) if n.get("class") == "android.widget.EditText"]
        index = int(wanted.split(":")[1]) - 1
        return fields[index] if index < len(fields) else None
    if wanted.endswith("*"):
        return next((n for n in nodes(path, native) if called(n, lambda name: name.startswith(wanted[:-1]))), None)
    return next((n for n in nodes(path, native) if called(n, lambda name: name == wanted)), None)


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
