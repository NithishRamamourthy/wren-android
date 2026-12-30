#!/usr/bin/env python3
"""Checks a built Wren APK: check_apk.py <apk> [--no-engine], and the watch app's: check_apk.py --watch <apk>

- the native programs Wren runs are in it, for arm64, laid out for phones with 16 KB memory pages, and stored so that
  Android extracts them to disk (they are run as programs, which only works from disk);
- the files Wren reads from its assets are there, licences included;
- every component the manifests in app/src declare is a class in the source.

The watch app: no internet nor any other permission that its manifest doesn't ask for, no native libraries, and not the
made-up phone of the build for testing.
"""
import os
import re
import sys
import zipfile

sys.dont_write_bytecode = True
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "tools"))
from elf import PAGE_16K, elf_info  # noqa: E402

LIBS = ["libproot.so", "libproot-loader.so", "libtalloc.so", "libandroid-shmem.so",
        "libwrenpty.so", "libwrenstt.so", "libwrenwake.so", "libwrentts.so", "libwrenopencl.so"]
ENGINE = ["libbuddyengine.so", "libc++_shared.so"]
AARCH64 = 183


WATCH = "watch-app/src/main/AndroidManifest.xml"


def components(folders=("app/src/main", "app/src/screen", "app/src/full", "app/src/watch"),
               manifests=("app/src/main/AndroidManifest.xml", "app/src/full/AndroidManifest.xml")):
    """Each .Name the manifests declare, without a class of that name in the source."""
    java = set()
    for top in folders:
        for d, _, files in os.walk(os.path.join(ROOT, top, "java")):
            java.update(f[:-5] for f in files if f.endswith(".java"))
    missing = []
    for m in manifests:
        text = re.sub(r"<!--.*?-->", "", open(os.path.join(ROOT, m), encoding="utf-8").read(), flags=re.S)
        for tag in re.findall(r"<(?:application|activity|service|receiver|provider)\s[^>]*>", text):
            name = re.search(r'android:name="\.([\w$]+)"', tag)
            if name and name.group(1).split("$")[0] not in java:
                missing.append(name.group(1))
    return missing


def watch(path):
    problems = ["no class for the component " + n for n in components(("watch-app/src/main", "app/src/watch"), (WATCH,))]
    asked = set(re.findall(r'uses-permission\s+android:name="([\w.]+)"', open(os.path.join(ROOT, WATCH), encoding="utf-8").read()))
    with zipfile.ZipFile(path) as apk:
        names = apk.namelist()
        problems += ["a native library: " + n for n in names if n.startswith("lib/")]
        # the manifest is binary: its texts are in it as UTF-16 or as UTF-8
        text = apk.read("AndroidManifest.xml")
        there = set()
        for raw in (text.decode("utf-16-le", "ignore"), text[1:].decode("utf-16-le", "ignore"), text.decode("latin-1")):
            there.update(re.findall(r"android\.permission\.[A-Z_]+", raw))
        problems += ["a permission it doesn't ask for: " + p for p in sorted(there - asked)]
        problems += ["not asked for: " + p for p in sorted(asked - there)]
        if any(b"Ldev/nithish/wren/WearStub;" in apk.read(n) for n in names if n.endswith(".dex")):
            problems.append("the made-up phone of the build for testing is in it")
    print("%s: %.1f MB, permissions: %s" % (path, os.path.getsize(path) / 1e6, ", ".join(sorted(p.split(".")[-1] for p in there))))
    return problems


def main(argv):
    if argv[0] == "--watch":
        problems = watch(argv[1])
        for p in problems:
            print("  PROBLEM " + p)
        print("check_apk: " + ("FAIL" if problems else "PASS"))
        return 1 if problems else 0
    problems = ["no class for the component " + n for n in components()]
    engine = "--no-engine" not in argv
    argv = [a for a in argv if a != "--no-engine"]
    with zipfile.ZipFile(argv[0]) as apk:
        names = {i.filename: i for i in apk.infolist()}
        libs = [n for n in names if n.startswith("lib/")]
        for n in libs:
            if not n.startswith("lib/arm64-v8a/"):
                problems.append("a library for another processor: " + n)
            info = elf_info(apk.read(n))
            # the engine's Hexagon module runs on the phone's signal processor, not on its CPU
            if info and info[0] == AARCH64 and (not info[1] or min(info[1]) < PAGE_16K):
                problems.append(n + ": not laid out for 16 KB memory pages")
        for lib in LIBS + (ENGINE if engine else []):
            if "lib/arm64-v8a/" + lib not in names:
                problems.append("missing: " + lib)
        assets = [os.path.join(d, f) for top in ("main", "full")
                  for d, _, files in os.walk(os.path.join(ROOT, "app/src", top, "assets")) for f in files]
        wanted = ["assets/" + os.path.relpath(f, ROOT).split("/assets/", 1)[1] for f in assets]
        # assets/linux and assets/third_party are links to those folders
        for d, dirs, files in os.walk(os.path.join(ROOT, "linux")):
            dirs[:] = [x for x in dirs if x not in ("test", "__pycache__")]
            wanted += ["assets/" + os.path.relpath(os.path.join(d, f), ROOT) for f in files]
        wanted += ["assets/third_party/buddy/LICENSE", "assets/third_party/proot-LICENSE.txt"]
        for inside in wanted:
            if inside not in names:
                problems.append("missing: " + inside)
        size = os.path.getsize(argv[0]) / 1e6
        print("%s: %.1f MB, %d libraries, %d assets of Wren's" % (argv[0], size, len(libs), len(wanted)))
        for n in sorted(libs):
            print("  %-45s %9d bytes" % (n, names[n].file_size))
    for p in problems:
        print("  PROBLEM " + p)
    print("check_apk: " + ("FAIL" if problems else "PASS"))
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
