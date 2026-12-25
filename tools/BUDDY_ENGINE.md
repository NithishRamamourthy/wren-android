# Buddy Engine in the APK

The engine by Hamdi Ghorbel (https://github.com/ghorbelhamdi/buddy-engine) runs only Qwen4-35B-A3B, and a build
without it doesn't offer that model. Other models keep llama.cpp's official build. No model files or service keys
belong in the APK.

`tools/engine_for_gradle.sh` takes the engine from its repo at the commit in `tools/ENGINE_COMMIT`, builds it with the
NDK, and puts it in `app/src/engine`, where Gradle picks it up. Raise `tools/ENGINE_COMMIT` to ship a newer engine.
The Hexagon module (`libbuddy_q8_skel.so`) isn't built there, so the engine runs on the GPU and CPU.

The packer validates architecture, required identifiers and duplicate
entries before appending the libraries and license notices to the unsigned
APK. Run `python3 tools/pack_buddy_engine_test.py` for fixture tests.
The normal build then aligns and signs the result.

With the matching DSP packaged on SM8650, Auto tries the combined
CPU, GPU and Hexagon configuration first. If startup fails, it retries
with CPU and GPU, then CPU only. Explicit NPU uses CPU plus Hexagon.
When the module is absent or incompatible, explicit NPU doesn't start
Qwen4 and says to pick Auto instead. For a live test, verify a positive `hvx_calls`
count in the engine log after a prompt. The selected device label alone
does not demonstrate that the DSP accepted work.
