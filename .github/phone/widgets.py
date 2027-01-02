"""Puts the widgets on a bare home screen of the checks' own, and on the phone's real one. Branch widgets-check only.
    widgets.py PART NEW_APK OLD_APK"""
import base64, io, re, subprocess, sys, time
from PIL import Image, ImageChops
PART, NEW, OLD = sys.argv[1:4]
APP = "com.anaskhan.jantri.trial"; HOST = f"{APP}/com.anaskhan.jantri.trial.WidgetHost"; N = "com.anaskhan.jantri.notify."
bad = []; t0 = time.time()
def adb(*a, raw=False):
    for _ in range(5):
        r = subprocess.run(["adb", *a], capture_output=True, timeout=240)
        if not r.returncode or not re.search(rb"closed|offline|no devices", r.stderr): break
        time.sleep(3); subprocess.run(["timeout", "60", "adb", "wait-for-device"])
    return r.stdout if raw else (r.stdout + r.stderr).decode(errors="replace")
sh = lambda s: adb("shell", s)
def say(*a): print(f"[{time.time()-t0:5.0f}]", *a, flush=True)
def check(name, ok, more=""):
    say("OK  " if ok else "BAD ", name, more)
    if not ok: bad.append(name)
def grab(): return Image.open(io.BytesIO(adb("exec-out", "screencap", "-p", raw=True))).convert("RGB")
def pic(name, im=None, wide=720, q=80):
    im = im or grab(); im = im.resize((wide, im.height * wide // im.width), Image.LANCZOS); b = io.BytesIO(); im.save(b, "JPEG", quality=q, optimize=True); s = base64.b64encode(b.getvalue()).decode()
    for i in range(0, len(s), 4000): print(f"PIC {name} {i//4000:04d} {s[i:i+4000]}", flush=True)
def seen():
    for _ in range(5):
        sh("uiautomator dump /sdcard/w.xml"); p = sh("cat /sdcard/w.xml")
        out = [(t or d, tuple(map(int, b))) for t, d, *b in re.findall(r'text="([^"]*)"[^>]*?content-desc="([^"]*)"[^>]*?bounds="\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]"', p) if t or d]
        if out: return out
        time.sleep(2)
    return []
def press(*texts, hold=False, wait=3):
    for _ in range(6):
        for n, (a, b, c, d) in seen():
            if any(n.lower().startswith(t.lower()) for t in texts):
                x, y = (a+c)//2, (b+d)//2; sh(f"input swipe {x} {y} {x} {y} 1500" if hold else f"input tap {x} {y}"); time.sleep(wait); return True
        time.sleep(2)
    say("   not found", texts, [n for n, _ in seen()][:25]); return False
def board(s, wait=9): say(sh(f"am start -W -n {HOST} --es board '{s}'").strip().replace("\n", " ")[:160]); time.sleep(wait)
def trouble(where):
    log = adb("logcat", "-d", "-v", "brief"); hit = [l for l in log.splitlines() if re.search(r"FATAL EXCEPTION|maximum bitmap|RemoteViews.*(Exception|can't|Couldn)|WidgetHost.*REFUSED|InflateException|Problem loading widget|OutOfMemory|AppWidgetHostView.*(rror|Ex)", l)]
    check(f"{where}: nothing went wrong in the log", not hit, "\n".join(hit[:12])); adb("logcat", "-c")
def night(on): sh(f"cmd uimode night {'yes' if on else 'no'}"); time.sleep(4)
def clock(hm): sh("settings put global auto_time 0"); sh("settings put global auto_time_zone 0"); sh(f"date 0102{hm[:2]}{hm[3:5]}2027.{hm[6:8]}"); time.sleep(3); say("clock", sh("date").strip())
def start():
    adb("root"); time.sleep(5); subprocess.run(["adb", "wait-for-device"])
    sh("cmd alarm set-timezone Asia/Kolkata; setprop persist.sys.timezone Asia/Kolkata"); sh("settings put system time_12_24 12"); sh("input keyevent 82"); sh("settings put secure immersive_mode_confirmations confirmed"); adb("logcat", "-c")
def grant(): say("grant", sh(f"appwidget grantbind --package {APP} --user 0").strip())
D = ["TASBIH", "ZAMEEN", "ZEENA", "SAAYA", "SAAHUL"]
B1 = "FullWidget,34,20,344,500,{d},{l};NextWidget,34,536,166,166,{d},{l};HijriDateWidget,212,536,166,166,{d},{l}"
B2 = "HijriMonthWidget,34,20,344,344,{d},{l};TodayWidget,34,380,344,166,{d},{l};PrayersWidget,34,562,344,84,{d},{l}"
B3 = "WeekWidget,34,20,344,220,{d},{l};MoonWidget,34,256,166,166,{d},{l};RamadanWidget,212,256,166,166,{d},{l};PrayersWidget,34,438,300,200,{d},{l}"
SMALL = "FullWidget,10,10,250,320,{d},{l};NextWidget,10,340,110,110,{d},{l};HijriDateWidget,130,340,110,110,{d},{l};PrayersWidget,10,460,250,60,{d},{l};TodayWidget,10,530,250,110,{d},{l}"
fill = lambda b, d, l: b.replace("{d}", d).replace("{l}", l)
def clear(): sh(f"run-as {APP} true"); sh(f"pm clear {APP}"); grant()
start(); grant(); clock("09:41:00")
if PART in ("one", "two"):
    for d in (D[:3] if PART == "one" else D[3:]):
        for n, b in (("full", B1), ("month", B2), ("rest", B3), ("tall", "FullWidget,34,20,300,727,{d},{l}")):
            clear(); night(False); board(fill(b, d, "SYSTEM"), 14); day = grab(); pic(f"{d}-{n}-day", day); night(True); dark = grab(); pic(f"{d}-{n}-night", dark)
            dl, nl = (sum(i.resize((1, 1)).getpixel((0, 0))) for i in (day, dark)); check(f"{d} {n}: turns with the phone", dl - nl > 25, f"{dl} {nl}")
        trouble(d)
if PART == "moves":
    clear(); night(False); board(fill(B1, "TASBIH", "LIGHT")); a = grab(); time.sleep(4); b = grab(); box = ImageChops.difference(a, b).getbbox(); check("the countdown runs", bool(box), box)
    words = lambda: (re.findall(r"WORDS (.*)", adb("logcat", "-d", "-v", "raw", "-s", "WidgetHost")) or [""])[-1].split(" | ")
    w = words(); say(w); m = next((re.search(r"Next prayer: (\w+) at (\d+):(\d+)\s(AM|PM)", x) for x in w if "Next prayer:" in x), None)
    check("the next prayer is read out", bool(m))
    for leave in ("default", "allow"):
        sh(f"appops set {APP} SCHEDULE_EXACT_ALARM {leave}"); w = words(); m = next((re.search(r"Next prayer: (\w+) at (\d+):(\d+)\s(AM|PM)", x) for x in w if "Next prayer:" in x), None)
        if not m: check("a next prayer to wait for", False); break
        h = int(m[2]) % 12 + (12 if m[4] == "PM" else 0); s = h*3600 + int(m[3])*60 - 40; clock("%02d:%02d:%02d" % (s//3600, s//60 % 60, s % 60)); time.sleep(8); before = words(); pic("before-prayer"); say(sh(f"dumpsys alarm | grep -A4 WidgetTurn | head -12")); time.sleep(45); after = words(); pic("after-prayer" if leave == "default" else "after-prayer-exact")
        say(sh("date").strip(), before); say(after); check(f"it moves on by itself when the prayer comes ({leave})", m[1] in " ".join(before) and f"Next prayer: {m[1]}" not in " ".join(after) and "Next prayer" in " ".join(after))
    clock("23:59:25"); time.sleep(8); before = words(); time.sleep(80); after = words(); say(before); say(after); check("the day turns at midnight", "2 January" in " ".join(before) and "3 January" in " ".join(after)); pic("after-midnight")
    clock("09:41:00"); time.sleep(6); night(False)
    say("-- design page"); wid = re.findall(r"PLACED NextWidget (\d+)", adb("logcat", "-d"))[-1:]; say(wid)
    if wid:
        sh(f"am start -W -n {APP}/com.anaskhan.jantri.notify.WidgetDesignActivity --ei appWidgetId {wid[0]}"); time.sleep(8); pic("design-page"); check("designs are offered", press("Saaya")); press("Dark"); pic("design-page-saaya"); check("it can be saved", press("Save", "Add widget")); time.sleep(4); board(B1.replace(",{d},{l}", "")); pic("after-choosing")
    sh(f"am start -W -n {APP}/com.anaskhan.jantri.notify.WidgetDesignActivity --ei appWidgetId 99999"); time.sleep(4); check("a stranger's widget is turned away", "WidgetDesignActivity" not in sh("dumpsys activity activities | grep -i ResumedActivity"))
    trouble("moves")
    say("-- restart"); adb("reboot"); time.sleep(20); subprocess.run(["adb", "wait-for-device"]); subprocess.run("timeout 300 bash -c 'until [ \"$(adb shell getprop sys.boot_completed | tr -d \"\\r\")\" = 1 ]; do sleep 3; done'", shell=True); time.sleep(30); adb("root"); time.sleep(5); subprocess.run(["adb", "wait-for-device"]); sh("input keyevent 82"); board(B1.replace(",{d},{l}", ""), 15); pic("after-restart"); w = words(); say(w); check("after a restart the widgets are right", any("Next prayer" in x for x in w)); trouble("restart")
if PART == "small":
    sh("wm size 720x1280; wm density 320"); time.sleep(4)
    for d in D:
        clear(); night(False); board(fill(SMALL, d, "SYSTEM"), 12); pic(f"small-{d}-day"); night(True); pic(f"small-{d}-night")
    sh("settings put system font_scale 1.5"); time.sleep(3); clear(); night(False); board(fill(SMALL, "TASBIH", "LIGHT"), 12); pic("small-large-text"); trouble("small"); sh("settings put system font_scale 1.0")
if PART == "update":
    say(adb("uninstall", APP)); say(adb("install", "-r", "-g", OLD)); grant(); night(False)
    b = "TodayWidget,34,20,344,166;PrayersWidget,34,202,344,120;MoonWidget,34,338,166,166;NextWidget,212,338,166,166;WeekWidget,34,520,344,200;RamadanWidget,34,736,166,166"
    board(b, 14); pic("old-widgets"); say(seen()[:8]); sh("input keyevent 3"); say(adb("install", "-r", "-g", NEW)); time.sleep(25); board(b, 12); pic("old-widgets-after-update"); w = seen(); say(w[:8]); check("all six are still there", len([1 for n, _ in w if len(n) > 12]) >= 6); night(True); pic("old-widgets-after-update-night"); trouble("update")
if PART == "launcher":
    night(False)
    for name in ("The whole day", "Next prayer"):
        sh(f"am start -W -f 0x10008000 -n {APP}/com.anaskhan.jantri.MainActivity --es go widget"); time.sleep(12)
        if name == "The whole day": press("Not now"); time.sleep(3)
        pic(f"add-{name[:3]}-list"); press(name); time.sleep(4); pic(f"add-{name[:3]}-ask"); press("Add to home screen", "Add automatically", "Add"); time.sleep(8); pic(f"add-{name[:3]}-then")
        if any(n.startswith("Widget design") for n, _ in seen()): press("Zameen"); press("Add widget", "Save")
        sh("input keyevent 3"); time.sleep(6); pic(f"home-{name[:3]}")
    say([n for n, _ in seen()]); sh("input swipe 900 1200 150 1200 250"); time.sleep(3); pic("home-next-page"); say([n for n, _ in seen()])
    sh(f"am start -W -n {APP}/com.anaskhan.jantri.MainActivity"); time.sleep(6); press("Settings"); press("Design", wait=6); [sh("input swipe 500 1700 500 900 700") or time.sleep(1.5) for _ in range(8) if not any(n == "Add a widget" and b[3] < 2000 for n, b in seen())]; time.sleep(2); pic("settings-end"); check("the widget is in the list", press("The whole day", wait=7)); pic("settings-open"); sh("input keyevent 3"); time.sleep(3); press("Next prayer", hold=True); pic("held"); say([n for n, _ in seen()]); trouble("launcher")
say("RESULT", "all right" if not bad else f"{len(bad)} BAD: {bad}"); sys.exit(1 if bad else 0)
