#!/usr/bin/env python3
"""Checks a built Wren APK: check_apk.py <apk> [--no-engine]

- the native programs Wren runs are in it, for arm64, laid out for phones with 16 KB memory pages, and stored so that
  Android extracts them to disk (they are run as programs, which only works from disk);
- the files Wren reads from its assets are there, licences included;
- every component the manifests in app/src declare is a class in the source.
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
        "libwrenpty.so", "libwrenstt.so", "libwrenwake.so", "libwrenopencl.so"]
ENGINE = ["libbuddyengine.so", "libc++_shared.so"]
AARCH64 = 183


def components():
    """Each .Name the manifests declare, without a class of that name in the source."""
    java = set()
    for top in ("main", "screen", "full"):
        for d, _, files in os.walk(os.path.join(ROOT, "app/src", top, "java")):
            java.update(f[:-5] for f in files if f.endswith(".java"))
    missing = []
    for m in ("app/src/main/AndroidManifest.xml", "app/src/full/AndroidManifest.xml"):
        text = re.sub(r"<!--.*?-->", "", open(os.path.join(ROOT, m), encoding="utf-8").read(), flags=re.S)
        for tag in re.findall(r"<(?:application|activity|service|receiver|provider)\s[^>]*>", text):
            name = re.search(r'android:name="\.([\w$]+)"', tag)
            if name and name.group(1).split("$")[0] not in java:
                missing.append(name.group(1))
    return missing


def main(argv):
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
