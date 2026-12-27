#!/usr/bin/env python3
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
"""Turns Buddy's source, as imported from https://github.com/ghorbelhamdi/buddy-android, into Wren's names.

  tools/rename_from_buddy.py <folder>

Run on a fresh import of Buddy's folders (app, watch-app, linux, native, tools, mcp-bridge, docs), before Wren's own
changes. It renames the Java package, the classes, the files, the paths in the built-in Linux and the app's name in
every language, and moves the local ports and the watch's Bluetooth services, so that Wren and Buddy can be installed
side by side. What stays Buddy's: the on-phone engine, a separate project with that name (its files, its settings and
its model files), and third_party.
"""
import os
import re
import sys

SKIP = {".git", "third_party", "build", ".gradle", "fonts"}
# names of the Buddy Engine and links to its author's pages: not Wren's to rename
KEEP = re.compile(
    r"https?://[^\s\"'<>)]*ghorbelhamdi[^\s\"'<>)]*|github\.com/ghorbelhamdi\S*|ghorbelhamdi/[\w.-]+"
    r"|[Ll]ib[Bb]uddy(?:[Ee]ngine|_q8_skel)\w*|buddy_q8_skel\w*|build/buddy-engine|assets/buddy-engine|BuddyQ8\w*"
    r"|Buddy Engine|buddy-engine|Buddy engine|buddy_engine|BUDDY_ENGINE\w*|buddyengine"
    r"|[Bb]uddyEngine\w*|[Gg]emma[- ]4[- ][Ee]2[Bb][- ][Bb]uddy[\w.-]*|Qwen4-35B-A3B-buddy-experts"
    r"|rename_from_buddy|third_party/buddy")
# what the engine reads from its environment (BuddyEngine.java, OnPhone.java and their tests)
ENGINE_FILES = ("BuddyEngine.java", "BuddyEngineTest.java")
PORTS = {"8765": "8785", "8766": "8786", "8767": "8787", "8771": "8791", "8772": "8792", "8773": "8793",
         "8774": "8794", "8775": "8795"}
# The Bluetooth services a watch looks for: with Buddy's, a watch would reach whichever of the two apps began to listen first
SERVICES = {"a2a88b5f-61d5-4495-8caf-5b6028c7c869": "a2851d6b-b56a-43b1-8dfa-753f330857b8",
            "668019e1-f4b3-47c0-8c1e-045b3073625e": "79ab916b-e66a-4eb8-9e10-d17f72fdb6c5"}
PORT = re.compile(r"(?<![\w.])(%s)(?![\w])" % "|".join(PORTS))


def words(s):
    s = s.replace("app.buddy.assistant", "dev.nithish.wren").replace("app/buddy/assistant", "dev/nithish/wren")
    s = s.replace("app_buddy_assistant", "dev_nithish_wren")
    return s.replace("BUDDY", "WREN").replace("Buddy", "Wren").replace("buddy", "wren")


# Suffixes that follow a name's last sound: "Buddy" ends in a vowel, "Wren" in a consonant.
def suffixes(path, s):
    folder = path.split(os.sep)
    if any(f == "values-tr" for f in folder):
        for a, b in (("nin", "in"), ("nın", "in"), ("yi", "i"), ("yı", "i"), ("ye", "e"), ("ya", "e"), ("yle", "le"),
                     ("yla", "le"), ("ydi", "di"), ("yken", "ken"), ("ysa", "se"), ("yse", "se")):
            s = re.sub(r"(Wren\\?['’])%s\b" % a, r"\g<1>%s" % b, s)
    if any(f == "values-ko" for f in folder):
        for a, b in (("가", "이"), ("를", "을"), ("는", "은"), ("와", "과"), ("로", "으로"), ("라는", "이라는"), ("예요", "이에요"),
                     ("랑", "이랑"), ("나", "이나"), ("였", "이었")):
            s = re.sub(r"Wren%s(?![가-힣])" % a if a != "였" else "Wren였", "Wren" + b, s)
    for lang, pairs in (("values-cs", (("Wrenho", "Wrena"), ("Wrenmu", "Wrenovi"), ("Wrenm", "Wrenem"))),
                        ("values-pl", (("Wren\\'ego", "Wrena"), ("Wren\\'emu", "Wrenowi"), ("Wrenm", "Wrenem")))):
        if lang in folder:
            for a, b in pairs:
                s = re.sub(re.escape(a) + r"(?!\w)", b, s)
    return s


def text(path, s):
    engine = os.path.basename(path) in ENGINE_FILES
    out, at = [], 0
    for m in KEEP.finditer(s):
        out += [words(s[at:m.start()]), m.group()]
        at = m.end()
    s = "".join(out + [words(s[at:])])
    if engine:  # the engine's own environment names
        s = re.sub(r"\bWREN_(?=[A-Z0-9_]+)", "BUDDY_", s)
    for a, b in SERVICES.items():
        s = s.replace(a, b)
    s = s.replace("WearUi.ORANGE", "WearUi.ACCENT")  # (Wren's isn't)
    s = PORT.sub(lambda m: PORTS[m.group()], s)
    return suffixes(path, s)


def main(root):
    for d, dirs, files in os.walk(root):
        dirs[:] = [x for x in dirs if x not in SKIP]
        for f in files:
            p = os.path.join(d, f)
            if os.path.islink(p) or f in ("rename_from_buddy.py", "gradle-wrapper.jar"):
                continue
            try:
                s = open(p, encoding="utf-8", newline="").read()
            except UnicodeDecodeError:
                print("left as it is:", p)
                continue
            n = text(os.path.relpath(p, root), s)
            if n != s:
                open(p, "w", encoding="utf-8", newline="").write(n)
    for d, dirs, files in os.walk(root, topdown=False):
        if set(os.path.relpath(d, root).split(os.sep)) & SKIP:
            continue
        for f in files + dirs:
            n = text("", f)
            if n != f and f not in SKIP:
                os.rename(os.path.join(d, f), os.path.join(d, n))
    for d, dirs, files in list(os.walk(root)):  # app/wren/assistant → dev/nithish/wren
        if d.endswith(os.path.join("app", "wren", "assistant")):
            base = d[:-len(os.path.join("app", "wren", "assistant"))]
            os.makedirs(os.path.join(base, "dev", "nithish"), exist_ok=True)
            os.rename(d, os.path.join(base, "dev", "nithish", "wren"))
            os.removedirs(os.path.join(base, "app", "wren"))


if __name__ == "__main__":
    main(sys.argv[1])
