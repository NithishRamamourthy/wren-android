#!/usr/bin/env python3
"""Prints screenshots into the log, small, for whoever can read that but not download the files:
pictures_in_log.py <folder> <name>..., without .png; several as one picture side by side with a + between them."""
import base64
import io
import sys

from PIL import Image


def main(folder, names, height=940):
    for name in names:
        parts = []
        for n in name.split("+"):
            try:
                m = Image.open("%s/%s.png" % (folder, n)).convert("RGB")
            except (OSError, SyntaxError):
                print("no picture " + n)
                continue
            m.thumbnail((420, height))
            parts.append(m)
        if not parts:
            continue
        all_ = Image.new("RGB", (sum(m.width for m in parts) + 8 * (len(parts) - 1), max(m.height for m in parts)), "white")
        x = 0
        for m in parts:
            all_.paste(m, (x, 0))
            x += m.width + 8
        b = io.BytesIO()
        all_.save(b, "JPEG", quality=45)
        print("PICTURE", name, base64.b64encode(b.getvalue()).decode())


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2:])
