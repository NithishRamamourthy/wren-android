#!/usr/bin/env python3
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
"""Checks the strings of Wren and of its watch app against their res folders:

- Every R.string, R.plurals and R.array the Java names, and every name it looks up with a literal
  getIdentifier("name", "string", ...), has a default (values/) in one of the res folders. javac only proves the name
  exists somewhere, and a string with no default crashes in every language that lacks it.
- Every resource that has a translation in some values-<language> folder also has a default.
- Each res folder holds each translatable string in all the languages, which are the values-<language> folders of
  app/src/main/res: one that is missing would show in English. No two res folders define the same resource in the
  same values folder.

Prints the problems and PASS or FAIL; exits 1 when it fails.
"""
import os
import re
import sys
import xml.etree.ElementTree as ET

TOOLS = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(TOOLS)
APPS = {  # app: its Java folders, its res folders
    "phone": (("app/src/main/java", "app/src/screen/java", "app/src/full/java", "app/src/watch/java"),
              ("app/src/main/res", "app/src/screen/res", "app/src/full/res")),
    "watch": (("watch-app/src/main/java", "app/src/watch/java"), ("watch-app/src/main/res",)),
}

MAIN_RES = "app/src/main/res"
# the resource types R.string, R.plurals and R.array name, by XML element
TYPES = {"string": "string", "plurals": "plurals", "string-array": "array", "integer-array": "array",
         "array": "array"}
LANGUAGE_DIR = re.compile(r"values(-[a-z]{2,3}(-r[A-Z]{2})?|-b\+[\w+]+)?$")


def read_res(path):
    """{(type, name): {values folder: translatable}} for the string resources of one res folder."""
    out = {}
    if not os.path.isdir(path):
        return out
    for d in sorted(os.listdir(path)):
        if not LANGUAGE_DIR.match(d):
            continue
        for f in sorted(os.listdir(os.path.join(path, d))):
            if not f.endswith(".xml"):
                continue
            try:
                root = ET.parse(os.path.join(path, d, f)).getroot()
            except ET.ParseError as e:
                raise SystemExit("%s: %s" % (os.path.join(path, d, f), e))
            for e in root:
                kind = TYPES.get(e.tag)
                if e.tag == "item" and e.get("type") in ("string", "plurals", "array"):
                    kind = e.get("type")
                if kind and e.get("name"):
                    out.setdefault((kind, e.get("name")), {})[d] = e.get("translatable") != "false"
    return out


def strip_comments(src, literals=True):
    """Java source without its comments, and without the text of its string and char literals unless literals is
    true; line numbers stay the same."""
    out, i, n = [], 0, len(src)
    while i < n:
        c = src[i]
        if c in "\"'":
            j = i + 1
            while j < n and src[j] != c and src[j] != "\n":
                j += 2 if src[j] == "\\" else 1
            out.append(src[i:j + 1] if literals else c + c)
            i = j + 1
        elif src.startswith("//", i):
            j = src.find("\n", i)
            i = n if j < 0 else j
        elif src.startswith("/*", i):
            j = src.find("*/", i + 2)
            out.append("\n" * src.count("\n", i, n if j < 0 else j))  # keeps the line numbers
            i = n if j < 0 else j + 2
        else:
            out.append(c)
            i += 1
    return "".join(out)


# the app's R (not android.R, the framework's own strings)
USE = re.compile(r"(?<!android\.)(?<![\w$])R\s*\.\s*(string|plurals|array)\s*\.\s*(\w+)")
LOOKUP = re.compile(r"getIdentifier\(\s*\"(\w+)\"\s*,\s*\"(string|plurals|array)\"")


def uses(dirs):
    """{(type, name): first 'file:line' that uses it} in the Java files under dirs."""
    out = {}
    for d in dirs:
        for dirpath, dirnames, files in os.walk(os.path.join(ROOT, d)):
            dirnames.sort()
            for f in sorted(files):
                if not f.endswith(".java"):
                    continue
                p = os.path.join(dirpath, f)
                with open(p, encoding="utf-8", errors="replace") as fh:
                    text = fh.read()
                # R names outside literals; the names getIdentifier looks up are literals
                for rx, src in ((USE, strip_comments(text, literals=False)), (LOOKUP, strip_comments(text))):
                    for m in rx.finditer(src):
                        key = (m.group(1), m.group(2)) if rx is USE else (m.group(2), m.group(1))
                        out.setdefault(key, "%s:%d" % (os.path.relpath(p, ROOT), src.count("\n", 0, m.start()) + 1))
    return out


def check(app):
    problems = []
    java, base = APPS[app]
    languages = sorted(d for d in os.listdir(os.path.join(ROOT, MAIN_RES)) if LANGUAGE_DIR.match(d))
    res = {p: read_res(os.path.join(ROOT, p)) for p in base}

    defaults, anywhere = set(), {}
    for p in base:
        for key, dirs in res[p].items():
            if "values" in dirs:
                defaults.add(key)
            anywhere.setdefault(key, p)

    used = uses(java)
    for key in sorted(used):
        if key not in defaults:
            where = " (only in %s, without values/)" % anywhere[key] if key in anywhere else ""
            problems.append("%s: R.%s.%s has no default%s" % (used[key], key[0], key[1], where))
    for key in sorted(set(anywhere) - defaults):
        if key not in used:
            problems.append("%s/%s: translated in %s but has no default" % (key[0], key[1], anywhere[key]))

    seen = {}
    for p in base:
        for key, dirs in sorted(res[p].items()):
            for d in dirs:
                if (key, d) in seen:
                    problems.append("%s/%s in %s/%s and %s/%s" % (key[0], key[1], seen[key, d], d, p, d))
                seen[key, d] = p
        for key, dirs in sorted(res[p].items()):
            if dirs.get("values"):
                missing = [d for d in languages if d not in dirs]
                if missing:
                    problems.append("%s: %s/%s is missing in %s" % (p, key[0], key[1], ", ".join(missing)))

    summary = "%d names used, %d defaults in %s" % (len(used), len(defaults), ", ".join(base))
    return problems, summary


def main():
    failed = 0
    for app in APPS:
        problems, summary = check(app)
        for p in problems:
            print("  " + p)
        print("strings_check %s: %s (%s)" % (app, "FAIL" if problems else "PASS", summary))
        failed |= bool(problems)
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
