// "Hey Wren", heard on the phone itself: loads sherpa-onnx's C API, which Wren downloads at runtime, and
// a small keyword model, then looks for the keywords in the sound on stdin until that closes.
// Started by dev.nithish.wren.WakeWord as its own process. Build: native/build.sh -> libwrenwake.so (a program)
//   usage: libwrenwake.so <model dir> <sherpa-onnx version it was built against> <threshold> <keywords> [library dir]
//          keywords: one a line, each as the model's tokens with spaces between them
//          library dir: where libsherpa-onnx-c-api.so and libonnxruntime.so are; without it, LD_LIBRARY_PATH says
//   in:  16-bit little-endian mono PCM at 16 kHz, without an end; the end of stdin ends it (so it ends when Wren does)
//   out: "READY <sherpa-onnx version>" once, then "WAKE" each time a keyword is heard;
//        "ERROR <why>" and exit 1 when it can't go on. sherpa-onnx's and ONNX Runtime's own messages go to stderr.
// Nothing is kept or passed on: the sound is only ever in this process's memory, about a second of it.
//
// The model runs only while there is something to hear. A quiet room costs next to nothing: the loudness of each 80 ms
// is compared with the room's own noise, and the model gets what is louder, with the 0.8 s before it and 1.2 s after.
#include <dlfcn.h>
#include <math.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "c-api.h"

#define SYM(name) typeof(&name) p_##name = (typeof(&name)) dlsym(h, #name); \
    if (!p_##name) { printf("ERROR sherpa-onnx has no %s\n", #name); return 1; }

#define BLOCK 1280 /* samples: 80 ms */
#define BEFORE 10  /* blocks the model gets from before the first loud one */
#define AFTER 15   /* blocks it goes on after the last loud one */
/** A block this quiet (RMS of samples in -1..1, about -60 dBFS) is never loud, however quiet the room is. */
#define SILENCE 0.001f
/** Loud is this many times the room's noise (about 5 dB). */
#define LOUDER 1.8f

int main(int argc, char **argv) {
    setvbuf(stdout, NULL, _IOLBF, 0);
    if (argc < 5) { printf("ERROR usage: wake <model dir> <sherpa-onnx version> <threshold> <keywords>\n"); return 2; }
    // by their full paths, so that it doesn't hang on LD_LIBRARY_PATH: ONNX Runtime first, which the other one needs
    char lib[4096] = "libsherpa-onnx-c-api.so";
    if (argc > 5) {
        snprintf(lib, sizeof lib, "%s/libonnxruntime.so", argv[5]);
        dlopen(lib, RTLD_NOW | RTLD_GLOBAL);
        snprintf(lib, sizeof lib, "%s/libsherpa-onnx-c-api.so", argv[5]);
    }
    void *h = dlopen(lib, RTLD_NOW);
    if (!h) { printf("ERROR %s\n", dlerror()); return 1; }
    // the version first: the structs below must be the ones this program was built with, or it may crash
    SYM(SherpaOnnxGetVersionStr)
    const char *version = p_SherpaOnnxGetVersionStr();
    if (!version || strcmp(version, argv[2]) != 0) {
        printf("ERROR sherpa-onnx %s is not %s\n", version ? version : "(unknown)", argv[2]);
        return 1;
    }
    SYM(SherpaOnnxCreateKeywordSpotter) SYM(SherpaOnnxCreateKeywordStream) SYM(SherpaOnnxOnlineStreamAcceptWaveform)
    SYM(SherpaOnnxIsKeywordStreamReady) SYM(SherpaOnnxDecodeKeywordStream) SYM(SherpaOnnxGetKeywordResult)
    SYM(SherpaOnnxDestroyKeywordResult) SYM(SherpaOnnxDestroyOnlineStream)
    char enc[4096], dec[4096], join[4096], tok[4096];
    snprintf(enc, sizeof enc, "%s/encoder.int8.onnx", argv[1]);
    snprintf(dec, sizeof dec, "%s/decoder.int8.onnx", argv[1]);
    snprintf(join, sizeof join, "%s/joiner.int8.onnx", argv[1]);
    snprintf(tok, sizeof tok, "%s/tokens.txt", argv[1]);
    SherpaOnnxKeywordSpotterConfig c;
    memset(&c, 0, sizeof c);
    c.feat_config.sample_rate = 16000;
    c.feat_config.feature_dim = 80;
    c.model_config.transducer.encoder = enc;
    c.model_config.transducer.decoder = dec;
    c.model_config.transducer.joiner = join;
    c.model_config.tokens = tok;
    c.model_config.num_threads = 1;
    c.model_config.provider = "cpu";
    c.max_active_paths = 16;
    c.num_trailing_blanks = 1;
    c.keywords_score = 1.0f;
    c.keywords_threshold = (float) atof(argv[3]);
    c.keywords_buf = argv[4];
    c.keywords_buf_size = (int32_t) strlen(argv[4]);
    const SherpaOnnxKeywordSpotter *k = p_SherpaOnnxCreateKeywordSpotter(&c);
    if (!k) { printf("ERROR the model didn't load\n"); return 1; }
    printf("READY %s\n", version);

    static int16_t pcm[BLOCK];
    static float ring[BEFORE][BLOCK];
    int held = 0, at = 0; // blocks in the ring, and where the next one goes
    int left = 0;         // blocks the model still gets; 0: it rests
    float noise = -1;
    const SherpaOnnxOnlineStream *s = NULL;
    while (fread(pcm, sizeof(int16_t), BLOCK, stdin) == BLOCK) {
        float *f = ring[at];
        double sum = 0;
        for (int i = 0; i < BLOCK; i++) {
            f[i] = pcm[i] / 32768.0f;
            sum += (double) f[i] * f[i];
        }
        float level = (float) sqrt(sum / BLOCK);
        // the room's noise: follows a quieter moment at once, a louder one slowly (doubles in about 10 s)
        noise = noise < 0 || level < noise ? level : noise + (level < noise * 1.0055f ? level - noise : noise * 0.0055f);
        if (noise < 1e-5f) noise = 1e-5f;
        int loud = level > SILENCE && level > noise * LOUDER;
        at = (at + 1) % BEFORE;
        if (held < BEFORE) held++;
        if (loud) {
            if (!s) { // from rest: a fresh stream, with what came just before
                s = p_SherpaOnnxCreateKeywordStream(k);
                if (!s) { printf("ERROR no stream\n"); return 1; }
                for (int i = held - 1; i > 0; i--)
                    p_SherpaOnnxOnlineStreamAcceptWaveform(s, 16000, ring[(at - 1 - i + 2 * BEFORE) % BEFORE], BLOCK);
            }
            left = AFTER + 1;
        }
        if (!s) continue;
        p_SherpaOnnxOnlineStreamAcceptWaveform(s, 16000, f, BLOCK);
        int heard = 0;
        while (!heard && p_SherpaOnnxIsKeywordStreamReady(k, s)) {
            p_SherpaOnnxDecodeKeywordStream(k, s);
            const SherpaOnnxKeywordResult *r = p_SherpaOnnxGetKeywordResult(k, s);
            heard = r && r->keyword && r->keyword[0];
            if (r) p_SherpaOnnxDestroyKeywordResult(r);
        }
        if (heard) puts("WAKE");
        if (heard || --left <= 0) {
            p_SherpaOnnxDestroyOnlineStream(s);
            s = NULL;
            left = held = 0;
        }
    }
    return 0;
}
