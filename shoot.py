# Temporary: the README's pictures, from the released Wren in an emulator. Usage: shoot.py <out folder>
import json, re, subprocess, sys, time, urllib.request
out, pkg = sys.argv[1], "dev.nithish.wren"
data = f"/data/data/{pkg}"
def adb(*a, **k): return subprocess.run(["adb", *a], capture_output=True, timeout=60, **k).stdout
def sh(c): return adb("shell", c).decode(errors="replace").replace("\r", "")
def shot(n, wait=1.5):
    time.sleep(wait); open(f"{out}/{n}.png", "wb").write(adb("exec-out", "screencap", "-p")); print("shot", n, flush=True)
def start(a, extra="", wait=2.5):
    r = sh(f"am start -W -n {pkg}/{a} {extra}"); print(a, [l for l in r.split("\n") if "rror" in l or "Status" in l]); time.sleep(wait)
def swipe(d=700): sh(f"input swipe 540 1700 540 {1700-d} 700"); time.sleep(.7)
def control(on):
    if on: sh(f"settings put secure enabled_accessibility_services {pkg}/{pkg}.WrenService; settings put secure accessibility_enabled 1")
    else: sh("settings delete secure enabled_accessibility_services")
    time.sleep(4)
def prefs(**kv):  # Wren stopped meanwhile, so it doesn't write over them
    sh(f"am force-stop {pkg}"); time.sleep(1)
    x = sh(f"cat {data}/shared_prefs/wren.xml") or "<map>\n</map>"
    x = re.sub(r"<map */>", "<map></map>", x)
    for k, v in kv.items():
        x = re.sub(rf'\s*<(boolean|string) name="{k}".*?(/>|</string>)', "", x)
        e = f'<boolean name="{k}" value="{str(v).lower()}" />' if isinstance(v, bool) else f'<string name="{k}">{v}</string>'
        x = x.replace("</map>", e + "</map>")
    put(x, "shared_prefs/wren.xml")
own = None
def put(text, path):
    open("/tmp/put", "w").write(text); adb("push", "/tmp/put", f"{data}/{path}")
    sh(f"chown {own}:{own} {data}/{path}; restorecon {data}/{path}")
def call(tool, **args):
    body = json.dumps({"jsonrpc": "2.0", "id": 1, "method": "tools/call", "params": {"name": tool, "arguments": args}}).encode()
    q = urllib.request.Request("http://127.0.0.1:8785/mcp", body, {"Authorization": "Bearer " + token, "Content-Type": "application/json", "Accept": "application/json, text/event-stream"})
    try:
        r = urllib.request.urlopen(q, timeout=40).read().decode()
        t = json.loads(r[r.index("{"):])["result"]["content"][0].get("text", "")
    except Exception as e: t = f"({e})"
    print(f"── {tool} {args}\n{t[:2500]}", flush=True); return t
def element(screen, *words):
    for w in words:
        for l in screen.split("\n"):
            m = re.match(r"\s*\[?(\d+)\]?", l)
            if m and w.lower() in l.lower(): return int(m[1])
def in_background(tool, **args):
    import threading; t = threading.Thread(target=call, args=(tool,), kwargs=args, daemon=True); t.start()

adb("root"); time.sleep(3); adb("wait-for-device")
print(adb("install", "-g", "wren.apk").decode())
sh("settings put global sysui_demo_allowed 1; settings put global window_animation_scale 0; settings put global transition_animation_scale 0; settings put system screen_off_timeout 1800000")
sh(f"dumpsys deviceidle whitelist +{pkg}")
def demo():
    d = "am broadcast -a com.android.systemui.demo -e command "
    sh("; ".join(d + x for x in ("enter", "clock -e hhmm 0900", "battery -e level 100 -e plugged false",
        "network -e wifi show -e level 4 -e fully true", "network -e mobile hide", "notifications -e visible false")))
demo()
own = sh(f"stat -c %u {data}").strip()
start(".MainActivity", wait=6); demo(); shot("a1-welcome")
sh(f"mkdir -p {data}/files/chats; chown {own}:{own} {data}/files/chats")
now = int(time.time() * 1000)
def chat(i, title, msgs, ago):
    put(json.dumps({"id": i, "backend": "claude", "title": title, "dev": False, "pinned": False, "auto_named": True, "updated": now - ago * 60000,
        "messages": [dict({"k": k, "t": t}, **({"w": {"k": 4, "t": "tap", "p": t, "ms": 900, "wren": True}} if k == "STEP" else {})) for k, t in msgs]}), f"files/chats/{i}.json")
prefs(onboarded=True, bubble=False, hands_free=True, token="0" * 48)
token = "0" * 48  # this throwaway emulator's only
chat("sample1", "Quiet until morning", [("NOTE", "Sample chat, written for this picture"),
    ("USER", "Turn on Do Not Disturb until 7 tomorrow"), ("STEP", "Opened Settings"), ("STEP", "Tapped “Do Not Disturb”"),
    ("WREN", "Do Not Disturb is on. It ends tomorrow at 7:00."),
    ("USER", "Write to Sam that I'm ten minutes late, but let me see it first"), ("STEP", "Opened Messages"), ("STEP", "Typed “I'm running ten minutes late, sorry!”"),
    ("WREN", "It's typed and not sent:\n\n> I'm running ten minutes late, sorry!\n\nShall I send it?")], 2)
chat("sample2", "Podcast for the drive", [("NOTE", "Sample chat"), ("USER", "Find a podcast for a 40 minute drive"), ("WREN", "I found three that fit. The first is queued.")], 55)
chat("sample3", "Free up some space", [("NOTE", "Sample chat"), ("USER", "What takes the most space on my phone?"), ("WREN", "Mostly videos. Shall I list the biggest ones?")], 190)
control(True); adb("forward", "tcp:8785", "tcp:8785")
start(".MainActivity"); shot("b1-chats")
start(".ChatActivity", "--es id sample1", 3); shot("b2-chat")
start(".SetupActivity"); shot("c1-settings")
for i in (2, 3, 4): swipe(); shot(f"c{i}-settings", .6)
start(".SetupActivity", "--es page voice")
for i in range(1, 9): shot(f"d{i}-voice", .6); swipe(600)
start(".SetupActivity", "--es page safety")
for i in range(1, 5): shot(f"e{i}-safety", .6); swipe(800)
start(".SetupActivity", "--es page agents")
for i in range(1, 4): shot(f"f{i}-agents", .6); swipe(900)
start(".ToolsActivity"); shot("g1-tools")
start(".SetupActivity", "--es page appearance"); shot("g2-appearance")
start(".AppPermissionsActivity", "", 5); shot("g3-permissions")
start(".RulesActivity"); shot("g4-rules")
put('{"id":"hands","title":"Hands-free","backend":"claude","dev":false,"messages":[]}', "files/chats/hands.json")
prefs(bubble=True); control(True); adb("forward", "tcp:8785", "tcp:8785"); demo()
sh("input keyevent HOME"); shot("h1-home", 3)
sh("input tap 955 632"); shot("h2-bubble-panel", 3)
sh("input keyevent BACK; input keyevent HOME"); time.sleep(1)
start(".ChatActivity", "--es id hands --es listen hands", 5); shot("h3-hands-free"); shot("h4-hands-free", 3)
sh("input keyevent SLEEP"); time.sleep(2); sh("input keyevent WAKEUP; wm dismiss-keyguard"); time.sleep(1); demo()

print("Show me how, for real: Wren's point_out over Android's Settings")
call("open_app", app="Settings"); time.sleep(2); s = call("read_screen")
e = element(s, "Battery", "Display")
if e is not None: in_background("point_out", marks=[{"element": e, "label": "Tap here"}]); shot("i1-point-out", 2.5)
time.sleep(1); call("point_out", marks=[])

print("An approval card, for real: a tap on Send")
call("press", button="home")
sh("am start -a android.intent.action.SENDTO -d sms:5550100 --es sms_body 'I am running ten minutes late, sorry'"); time.sleep(6)
shot("j1-messages"); s = call("read_screen")
for w in ("Use Messages without", "Got it", "Not now", "Skip", "No thanks", "OK"):
    e = element(s, w)
    if e is not None and element(s, "Send SMS", "Send encrypted", "Send message") is None: call("tap", element=e); time.sleep(3); s = call("read_screen")
shot("j2-messages")
e = element(s, "Send SMS", "Send encrypted", "Send message", "Send")
if e is not None: in_background("tap", element=e); shot("j3-approval", 4); shot("j4-approval", 2)
print(sh("logcat -d -b crash")[-3000:])
