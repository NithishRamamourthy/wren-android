// George, Wren's voice on the phone itself (Kokoro): loads sherpa-onnx's C API, which Wren downloads at runtime, loads
// the voice once, then turns sounds into speech until stdin closes.
// Started by dev.nithish.wren.George as its own process. Build: native/build.sh -> libwrentts.so (a program)
//   usage: libwrentts.so <model dir> <threads> <sherpa-onnx version it was built against> <speaker> <speed> [library dir]
//          library dir: where libsherpa-onnx-c-api.so and libonnxruntime.so are; without it, LD_LIBRARY_PATH says
//   in:  [4-byte big-endian n][n bytes of UTF-8: the sounds as Kokoro writes them, one sentence a line] ... ; n == 0 or
//        the end of stdin ends it (so it ends by itself when Wren does)
//   out: "READY <sherpa-onnx version>" once, then per request "PCM <sample rate> <bytes>" on a line of its own and that
//        many bytes of 16-bit little-endian mono sound; "ERROR <why>" and exit 1 when it can't go on.
//        sherpa-onnx's and ONNX Runtime's own messages go to stderr.
#include <dlfcn.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "c-api.h"

#define SYM(name) typeof(&name) p_##name = (typeof(&name)) dlsym(h, #name); \
    if (!p_##name) { printf("ERROR sherpa-onnx has no %s\n", #name); return 1; }

/** The most sounds taken in one go (Wren sends a few hundred bytes). */
#define MAX_BYTES 65536u

static int readn(void *buf, size_t n) {
    return fread(buf, 1, n, stdin) == n;
}

int main(int argc, char **argv) {
    if (argc < 6) { printf("ERROR usage: tts <model dir> <threads> <sherpa-onnx version> <speaker> <speed>\n"); return 2; }
    // by their full paths, so that it doesn't hang on LD_LIBRARY_PATH: ONNX Runtime first, which the other one needs
    char lib[4096] = "libsherpa-onnx-c-api.so";
    if (argc > 6) {
        snprintf(lib, sizeof lib, "%s/libonnxruntime.so", argv[6]);
        dlopen(lib, RTLD_NOW | RTLD_GLOBAL);
        snprintf(lib, sizeof lib, "%s/libsherpa-onnx-c-api.so", argv[6]);
    }
    void *h = dlopen(lib, RTLD_NOW);
    if (!h) { printf("ERROR %s\n", dlerror()); return 1; }
    // the version first: the structs below must be the ones this program was built with, or it may crash
    SYM(SherpaOnnxGetVersionStr)
    const char *version = p_SherpaOnnxGetVersionStr();
    if (!version || strcmp(version, argv[3]) != 0) {
        printf("ERROR sherpa-onnx %s is not %s\n", version ? version : "(unknown)", argv[3]);
        return 1;
    }
    SYM(SherpaOnnxCreateOfflineTts) SYM(SherpaOnnxOfflineTtsGenerateWithConfig)
    SYM(SherpaOnnxDestroyOfflineTtsGeneratedAudio)
    char model[4096], voices[4096], tokens[4096], lexicon[4096];
    snprintf(model, sizeof model, "%s/model.onnx", argv[1]);
    snprintf(voices, sizeof voices, "%s/voices.bin", argv[1]);
    snprintf(tokens, sizeof tokens, "%s/tokens.txt", argv[1]);
    snprintf(lexicon, sizeof lexicon, "%s/lexicon-gb-en.txt", argv[1]);
    SherpaOnnxOfflineTtsConfig c;
    memset(&c, 0, sizeof c);
    c.model.kokoro.model = model;
    c.model.kokoro.voices = voices;
    c.model.kokoro.tokens = tokens;
    c.model.kokoro.lexicon = lexicon; // (it asks for one, though Wren sends sounds, not words)
    c.model.num_threads = atoi(argv[2]) > 0 ? atoi(argv[2]) : 4;
    c.model.provider = "cpu";
    const SherpaOnnxOfflineTts *tts = p_SherpaOnnxCreateOfflineTts(&c);
    if (!tts) { printf("ERROR the voice didn't load\n"); return 1; }
    printf("READY %s\n", version);
    fflush(stdout);
    for (;;) {
        unsigned char len[4];
        if (!readn(len, 4)) return 0;
        uint32_t n = ((uint32_t) len[0] << 24) | ((uint32_t) len[1] << 16) | ((uint32_t) len[2] << 8) | len[3];
        if (n == 0) return 0;
        if (n > MAX_BYTES) { printf("ERROR a text of %u bytes\n", n); return 1; }
        unsigned char *text = malloc(n);
        int32_t *sounds = malloc(sizeof(int32_t) * n), *lens = malloc(sizeof(int32_t) * n);
        if (!text || !sounds || !lens) { printf("ERROR out of memory\n"); return 1; }
        if (!readn(text, n)) { printf("ERROR the text ended early\n"); return 1; }
        int32_t total = 0, lines = 0, line = 0;
        for (uint32_t i = 0; i < n; ) { // (Wren's own UTF-8, always whole: a cut sign at the end is left out)
            unsigned char b = text[i];
            int more = b < 0x80 ? 0 : b < 0xE0 ? 1 : b < 0xF0 ? 2 : 3;
            if (i + more >= n) break;
            int32_t p = more == 0 ? b : b & (0x3F >> more);
            for (int k = 1; k <= more; k++) p = p << 6 | (text[i + k] & 0x3F);
            i += more + 1;
            if (p != '\n') {
                sounds[total++] = p;
                line++;
            } else if (line) {
                lens[lines++] = line;
                line = 0;
            }
        }
        if (line) lens[lines++] = line;
        const SherpaOnnxGeneratedAudio *a = NULL;
        if (lines) {
            SherpaOnnxGenerationConfig g;
            memset(&g, 0, sizeof g);
            g.silence_scale = 0.2f;
            g.sid = atoi(argv[4]);
            g.speed = (float) atof(argv[5]);
            g.phoneme_codepoints = sounds;
            g.phoneme_codepoints_lens = lens;
            g.phoneme_codepoints_num_sentences = lines;
            a = p_SherpaOnnxOfflineTtsGenerateWithConfig(tts, "", &g, NULL, NULL);
            if (!a || a->n <= 0) { printf("ERROR no sound came of it\n"); return 1; }
        }
        int32_t m = a ? a->n : 0;
        int16_t *pcm = malloc(sizeof(int16_t) * (m + 1));
        if (!pcm) { printf("ERROR out of memory\n"); return 1; }
        for (int32_t i = 0; i < m; i++) {
            float f = a->samples[i];
            pcm[i] = (int16_t) ((f > 1 ? 1 : f < -1 ? -1 : f) * 32767);
        }
        printf("PCM %d %d\n", a ? a->sample_rate : 24000, m * 2);
        fwrite(pcm, sizeof(int16_t), m, stdout);
        fflush(stdout);
        if (a) p_SherpaOnnxDestroyOfflineTtsGeneratedAudio(a);
        free(pcm);
        free(text);
        free(sounds);
        free(lens);
    }
}
