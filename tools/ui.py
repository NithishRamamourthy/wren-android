#!/usr/bin/env python3
"""Reads and taps an emulator's screen by its texts, for the tests in tools/ (ANDROID_SERIAL says which emulator).

  ui.py see <text> [seconds]   waits until a text or a button's label holds it; prints that text
  ui.py tap <text> [seconds]   the same, then taps it; a text that starts with = has to be the whole one
  ui.py find <pattern> [seconds]   waits for a text that matches the regular expression; prints what matched
  ui.py texts                  prints everything the screen says

Exits with 1 when the time runs out, after printing what the screen says instead.
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


def adb(*a):
    return subprocess.run(["adb", "shell", *a], stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                          text=True, timeout=40).stdout


def nodes():
    """[(text, (x, y))] of what shows now; the text of a node, and its label. Nothing while the screen keeps moving, which
    uiautomator doesn't read: the tests switch animations off."""
    adb("rm", "-f", "/sdcard/ui.xml")
    try:
        said = adb("uiautomator", "dump", "/sdcard/ui.xml")
        root = ET.fromstring(adb("cat", "/sdcard/ui.xml"))
    except subprocess.TimeoutExpired:
        return []
    except ET.ParseError:
        return [("(uiautomator: %s)" % said.strip()[:80], (0, 0))]
    out = []
    for n in root.iter("node"):
        b = [int(x) for x in re.findall(r"-?\d+", n.get("bounds", ""))]
        if len(b) != 4 or b[2] <= b[0] or b[3] <= b[1]:
            continue
        for t in (n.get("text"), n.get("content-desc")):
            if t:
                out.append((t, ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)))
    return out


def main(what, text="", seconds="20"):
    if what == "texts":
        print(" | ".join(t.replace("\n", " / ") for t, _ in nodes()))
        return 0
    end = time.time() + float(seconds)
    while True:
        now = nodes()
        for t, (x, y) in now:
            if what == "find":
                m = re.search(text, t)
                hit = m.group() if m else None
            else:
                hit = t if (t.lower() == text[1:].lower() if text.startswith("=") else text.lower() in t.lower()) else None
            if hit is None:
                continue
            if what == "tap":
                adb("input", "tap", str(x), str(y))
            print(hit.replace("\n", " / "))
            return 0
        if time.time() > end:
            print("not on the screen: %s. It says: %s" % (text, " | ".join(t.replace("\n", " / ") for t, _ in now)[:600]))
            return 1
        time.sleep(1)


if __name__ == "__main__":
    sys.exit(main(*sys.argv[1:]))
