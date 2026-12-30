import sherpa_onnx, time, resource, sys
d, model, threads = sys.argv[1], sys.argv[2], int(sys.argv[3])
t=time.time()
c = sherpa_onnx.OfflineTtsConfig(model=sherpa_onnx.OfflineTtsModelConfig(
    kokoro=sherpa_onnx.OfflineTtsKokoroModelConfig(model=f"{d}/{model}", voices=f"{d}/voices.bin", tokens=f"{d}/tokens.txt", lexicon=f"{d}/lexicon-gb-en.txt"),
    num_threads=threads, provider="cpu"))
tts = sherpa_onnx.OfflineTts(c)
load=time.time()-t
out=[]
for s in ["Hello.", "Done, your reply is on its way.", "Your next ferry leaves at ten past four from the main wharf, and it takes about half an hour, so you will be home before dinner."]:
    t=time.time(); a=tts.generate(s, sid=26, speed=0.95); w=time.time()-t; l=len(a.samples)/a.sample_rate
    out.append(f"{w:.2f}s for {l:.1f}s")
print(model, "threads", threads, f"load {load:.1f}s", out, "MB", resource.getrusage(resource.RUSAGE_SELF).ru_maxrss//1024, flush=True)
