#!/usr/bin/env bash
# native/wake.c (the "Hey Wren" helper) on a computer, with a stand-in for sherpa-onnx that counts what it is given and
# "hears" the keyword in a loud enough stretch: the model rests in a quiet room, gets the sound from just before the
# first loud one, and the helper says so once; a wrong version is refused; the end of the sound ends it.
#   tools/wake-test.sh     needs a C compiler and Python 3. It tests the helper, not how well the real model hears.
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cat > "$out/stub.c" <<'C'
#include <math.h>
#include <stdio.h>
#include <stdlib.h>
#include "c-api.h"
struct SherpaOnnxOnlineStream { int samples, loud, decoded; };
const char *SherpaOnnxGetVersionStr(void) { return "2.0.1"; }
const SherpaOnnxKeywordSpotter *SherpaOnnxCreateKeywordSpotter(const SherpaOnnxKeywordSpotterConfig *c) {
    fprintf(stderr, "keywords %d %s\n", c->keywords_buf_size, c->model_config.transducer.encoder);
    return (const SherpaOnnxKeywordSpotter *) malloc(1);
}
const SherpaOnnxOnlineStream *SherpaOnnxCreateKeywordStream(const SherpaOnnxKeywordSpotter *k) {
    (void) k;
    fprintf(stderr, "stream\n");
    return calloc(1, sizeof(SherpaOnnxOnlineStream));
}
void SherpaOnnxOnlineStreamAcceptWaveform(const SherpaOnnxOnlineStream *s, int32_t rate, const float *f, int32_t n) {
    SherpaOnnxOnlineStream *m = (SherpaOnnxOnlineStream *) s;
    (void) rate;
    m->samples += n;
    for (int i = 0; i < n; i++) if (fabsf(f[i]) > 0.3f) m->loud++;
}
int32_t SherpaOnnxIsKeywordStreamReady(const SherpaOnnxKeywordSpotter *k, const SherpaOnnxOnlineStream *s) {
    (void) k;
    return s->samples - s->decoded >= 5120;
}
void SherpaOnnxDecodeKeywordStream(const SherpaOnnxKeywordSpotter *k, const SherpaOnnxOnlineStream *s) {
    (void) k;
    ((SherpaOnnxOnlineStream *) s)->decoded += 5120;
}
const SherpaOnnxKeywordResult *SherpaOnnxGetKeywordResult(const SherpaOnnxKeywordSpotter *k, const SherpaOnnxOnlineStream *s) {
    SherpaOnnxKeywordResult *r = calloc(1, sizeof *r);
    (void) k;
    r->keyword = s->loud > 6000 ? "HEY WREN" : "";
    return r;
}
void SherpaOnnxDestroyKeywordResult(const SherpaOnnxKeywordResult *r) { free((void *) r); }
void SherpaOnnxDestroyOnlineStream(const SherpaOnnxOnlineStream *s) { fprintf(stderr, "got %d\n", s->samples); free((void *) s); }
C
cc -O1 -Wall -shared -fPIC -Ithird_party/sherpa-onnx -o "$out/libsherpa-onnx-c-api.so" "$out/stub.c" -lm
cc -O1 -Wall -Wextra -Werror -Ithird_party/sherpa-onnx -o "$out/wake" native/wake.c -ldl -lm
cat > "$out/test.py" <<'P'
import os, random, struct, subprocess, sys
d = sys.argv[1]
random.seed(1)
def sound(seconds, level): return [random.uniform(-level, level) for _ in range(int(seconds * 16000))]
def run(samples, version="2.0.1"):
    b = b"".join(struct.pack("<h", int(max(-1, min(1, v)) * 32767)) for v in samples)
    p = subprocess.run([d + "/wake", "/models", version, "0.05", "A B\nC"], input=b, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                       env=dict(os.environ, LD_LIBRARY_PATH=d), timeout=60)
    return p.returncode, p.stdout.decode().split("\n")[:-1], p.stderr.decode().split("\n")[:-1]
bad = 0
def check(what, ok, got):
    global bad
    print(("ok   " if ok else "FAIL ") + what + ("" if ok else ": " + repr(got)))
    bad += not ok
r = run(sound(1, 0), "2.0.0")
check("a wrong version is refused", r[0] == 1 and r[1] == ["ERROR sherpa-onnx 2.0.1 is not 2.0.0"], r)
r = run(sound(60, 0.002))
check("the model rests in a quiet room", r[0] == 0 and r[1] == ["READY 2.0.1"] and r[2] == ["keywords 5 /models/encoder.int8.onnx"], r)
r = run(sound(5, 0.002) + sound(0.4, 0.2) + sound(5, 0.002))
got = [int(x.split()[1]) / 16000 for x in r[2] if x.startswith("got")]
check("a sound wakes it, with what came just before and after", r[1] == ["READY 2.0.1"] and len(got) == 1 and 2 < got[0] < 2.8, r)
r = run(sound(5, 0.002) + sound(1, 0.9) + sound(5, 0.002))
check("the keyword is said once", r[0] == 0 and r[1] == ["READY 2.0.1", "WAKE"], r)
r = run((sound(3, 0.002) + sound(1, 0.9)) * 3 + sound(3, 0.002))
check("and again each time", r[1].count("WAKE") == 3, r)
r = run(sound(2, 0.002) + sound(180, 0.05) + sound(1, 0.002))
got = sum(int(x.split()[1]) / 16000 for x in r[2] if x.startswith("got"))
check("a steady noise becomes the room's own", got < 90, got)
sys.exit(1 if bad else 0)
P
python3 -I "$out/test.py" "$out"
