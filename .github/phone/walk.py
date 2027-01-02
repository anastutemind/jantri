"""Walks through the trial app on a virtual phone with real taps and swipes, and keeps pictures and films of it.

    walk.py APK FOLDER DESIGN            zameen, tasbih, zeena, saaya or saahul: every page, dark and light
    walk.py APK FOLDER update OLD_APK    puts the app over an older one and looks for lost settings

It stops with an error if the app closes itself, if a page can be dragged sideways, or if a swipe leaves a page part way.
"""
import html
import json
import os
import re
import subprocess
import sys
import time

APK, OUT, PART = sys.argv[1:4]
APP = "com.anaskhan.jantri.trial"
wrong = []


def adb(*args, check=True, raw=False):
    # The line to a virtual phone drops now and then; a second try gets through.
    for _ in range(6):
        done = subprocess.run(["adb", *args], capture_output=True, timeout=240)
        if not done.returncode or not re.search(rb"closed|offline|not found|no devices", done.stderr):
            break
        time.sleep(3)
        if subprocess.run(["timeout", "60", "adb", "wait-for-device"]).returncode:
            raise SystemExit(f"The virtual phone is gone, at {args}")
    if check and done.returncode:
        raise SystemExit(f"adb {args}: {done.stderr.decode()}{done.stdout.decode()}")
    return done.stdout if raw else done.stdout.decode()


def shell(line, check=True):
    return adb("shell", line, check=check)


def shot(name):
    print(time.strftime("%H:%M:%S"), name, flush=True)
    picture = adb("exec-out", "screencap", "-p", raw=True)
    if name:
        open(f"{OUT}/{name}.png", "wb").write(picture)
    return picture


W, H = map(int, re.findall(r"(\d+)x(\d+)", shell("wm size"))[-1])


def tap(x, y, wait=1.6):
    shell(f"input tap {int(x * W)} {int(y * H)}")
    time.sleep(wait)


def swipe(x0, y0, x1, y1, ms, wait=1.4):
    shell(f"input swipe {int(x0 * W)} {int(y0 * H)} {int(x1 * W)} {int(y1 * H)} {ms}")
    time.sleep(wait)


def words():
    """What is on the screen, each with the middle and the edges of its place."""
    for _ in range(4):
        shell("uiautomator dump /sdcard/w.xml", check=False)
        page = shell("cat /sdcard/w.xml", check=False)
        found = re.findall(r'text="([^"]*)"[^>]*?content-desc="([^"]*)"[^>]*?bounds="\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]"', page)
        if found:
            return [(t or d, tuple(map(int, b))) for t, d, *b in found if t or d]
        time.sleep(1)
    wrong.append("the words on a page could not be read")
    return []


def only(seen):
    """The words that stand in one place alone, so that a place can be told from another."""
    names = [n for n, _ in seen]
    return {n: b for n, b in seen if names.count(n) == 1}


def press(text, wait=1.8):
    # A page that has just been opened may not have its words yet, as slowly as this phone draws.
    for _ in range(4):
        for name, (x0, y0, x1, y1) in words():
            if name.startswith(text):
                shell(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}")
                time.sleep(wait)
                return True
        time.sleep(1.5)
    wrong.append(f"could not find '{text}' among {[n for n, _ in words()][:12]}")
    return False


def tab(n, wait=2.0):
    tap((n + 0.5) / 5 * 0.93 + 0.035, BAR, wait)


def page_of(name):
    """Opens a time's own page. A tap can get lost while this slow phone is still drawing, so it is given a second one."""
    for _ in range(2):
        press(name, 3)
        if any(n == "Back" for n, _ in words()):
            return
    wrong.append(f"{name}'s own page did not open after two taps")


def film(name, act):
    shell(f"screenrecord --bit-rate 16000000 --time-limit 170 /sdcard/{name}.mp4 > /dev/null 2>&1 &")
    time.sleep(1.5)
    act()
    time.sleep(1)
    shell("pkill -INT screenrecord", check=False)
    time.sleep(3)
    adb("pull", f"/sdcard/{name}.mp4", f"{OUT}/{name}.mp4")


def top():
    for _ in range(6):
        swipe(0.5, 0.45, 0.5, 0.88, 450, 0.4)
    time.sleep(1)


def alive(where):
    if not shell(f"pidof {APP}", check=False).strip():
        wrong.append(f"the app closed itself: {where}")
        open(f"{OUT}/crash.txt", "w").write(adb("logcat", "-d", "-b", "crash"))
        launch()


def front(where):
    """The app is what is on the screen, not the phone's own home."""
    if APP not in shell("dumpsys activity activities | grep -m1 -i ResumedActivity", check=False):
        wrong.append(f"{where}: the app is no longer in front")
        launch()


def launch():
    print("open", flush=True)
    shell(f"timeout 60 am start -W -n {APP}/com.anaskhan.jantri.MainActivity", check=False)
    time.sleep(6)


def edges(where):
    """No word may run past the side of the screen."""
    seen = words()
    for name, (x0, _, x1, _) in seen:
        if x0 < 0 or x1 > W:
            wrong.append(f"{where}: '{name}' runs past the side, {x0} to {x1} of {W}")
    return seen


def sideways(where):
    """A page that only scrolls up and down must not move when it is pushed to the side."""
    before = {n: b for n, b in only(words()).items() if not re.search(r"\d:\d\d", n)}
    swipe(0.9, 0.5, 0.2, 0.52, 220)
    after = only(words())
    moved = [n for n, b in before.items() if n in after and abs(after[n][0] - b[0]) > 2]
    if moved:
        wrong.append(f"{where}: pushed to the side, these moved: {moved[:4]}")


def pages(design, look):
    for n, name in enumerate(("today", "ramadan", "moon", "duas", "settings")):
        tab(n, 3.5)
        shot(f"{design}-{look}-{n}-{name}")
        colours(f"{design}-{look}-{n}-{name}")
        alive(f"{design} {name}")
        front(f"{design} {look} {name}")
        seen = edges(f"{design} {look} {name}")
        print(f"   {len(seen)} words:", "; ".join(f"{t} {x0},{y0},{x1},{y1}" for t, (x0, y0, x1, y1) in seen), flush=True)
        if n < 3:
            sideways(f"{design} {look} {name}")
        for part in range(1, 4 if n in (0, 1, 2) else 2):
            swipe(0.5, 0.75, 0.5, 0.25, 500)
            shot(f"{design}-{look}-{n}-{name}-{part}")
        edges(f"{design} {look} {name}, further down")
        top()


DUAS = ("Good in both worlds", "When worry or debt", "Light on the tongue")


def dua():
    """Which dua of the three is open, and where the middle of its title stands. Its small name further down does not count."""
    for name, (x0, y0, x1, y1) in words():
        for n, title in enumerate(DUAS, 1):
            if name.startswith(title) and y0 < 0.6 * H:
                return n, (x0 + x1) / 2
    return 0, None


def duas(design):
    """Swipes that are quick, slow, short, slanted and cut off."""
    tab(3)
    press("Every day", 1.5)
    if dua()[0] != 1:
        wrong.append(f"{design} duas: the group opens on {dua()[0]}, not its first")

    def check(name, want):
        # The page is given time to come to rest, as slowly as this phone draws.
        for _ in range(6):
            at, middle = dua()
            if at == want and abs(middle - W / 2) <= 3:
                return
            time.sleep(1.5)
        wrong.append(f"{design} duas, {name}: on {at} with its middle at {middle}, not {want} at {W / 2}")

    y = 0.45
    swipe(0.85, y, 0.2, y, 180); check("quick swipe", 2)
    swipe(0.6, y, 0.52, y, 400); check("short swipe", 2)
    shot(f"{design}-dua-after-short-swipe")
    swipe(0.8, y, 0.25, y + 0.1, 260); check("slanted swipe", 3)
    swipe(0.8, y, 0.2, y, 200); check("swipe past the last", 3)
    # A finger that goes out and comes back again before it lets go.
    for kind, x in (("DOWN", 0.3), ("MOVE", 0.45), ("MOVE", 0.6), ("MOVE", 0.45), ("MOVE", 0.32), ("UP", 0.32)):
        shell(f"input motionevent {kind} {int(x * W)} {int(y * H)}")
    time.sleep(1.4)
    check("swipe taken back", 3)
    # A second swipe while the first is still settling. This phone draws about three times a second, so a shorter swipe
    # can reach the app as one press and one release with no movement between, which is not a swipe at all.
    shell(f"input swipe {int(0.2 * W)} {int(y * H)} {int(0.8 * W)} {int(y * H)} 700; input swipe {int(0.2 * W)} {int(y * H)} {int(0.8 * W)} {int(y * H)} 700")
    time.sleep(1.6)
    check("two swipes in a row", 1)
    shot(f"{design}-dua-after-swipes")


def settings_page(name):
    tab(4)
    # Settings opens where it was left, so go back to its list first.
    if any(n == "Back" for n, _ in words()):
        press("Back")
    press(name)


TITLES = {"zameen": "Zameen, the Earth", "tasbih": "Tasbih, the beads", "zeena": "Zeena, the stairs", "saaya": "Saaya, the shadow", "saahul": "Saahul, the weights"}


def choose(design):
    """Taps the picture of a design; the later ones stand further down."""
    for _ in range(5):
        spot = next((b for n, b in words() if n.startswith(TITLES[design])), None)
        # A row that lies under the bar would hand the tap to the bar.
        if spot and (spot[1] + spot[3]) / 2 < 0.8 * H:
            break
        swipe(0.5, 0.7, 0.5, 0.45, 500)
    press(TITLES[design], 3)


adb("root")
time.sleep(3)
adb("wait-for-device")
shell("settings put global auto_time 0")
shell("cmd uimode night yes")
shell("cmd alarm set-timezone Asia/Kolkata", check=False)
shell("setprop persist.sys.timezone Asia/Kolkata")
shell("date 123016522026.00")


def saved():
    """What the app keeps, read from its own file."""
    page = shell(f"cat /data/data/{APP}/shared_prefs/jantri.xml", check=False)
    kept = re.search(r'name="settings_v1">(.*?)</string>', page, re.S)
    return json.loads(html.unescape(kept.group(1))) if kept else {}


def opened(where):
    """How long Today takes to show its times; a page that stays blank is a fault."""
    began = time.time()
    while time.time() - began < 90:
        if any(n.startswith("Alert for") for n, _ in words()):
            print(f"{where}: its times were read {time.time() - began:.0f} s after it opened", flush=True)
            return
        time.sleep(1)
    wrong.append(f"{where}: Today shows no times after 90 s: {[n for n, _ in words()][:12]}")


def rings():
    """Moves the clock to just before the next alert and sees whether it comes."""
    now = shell("date '+%Y-%m-%d %H:%M:%S'").strip()
    page = shell("dumpsys alarm")
    due = sorted({w for block in re.findall(r"(?:RTC|ELAPSED)[^\n]*" + re.escape(APP) + r"[^\n]*\n(?:(?! *(?:RTC|ELAPSED)).*\n){0,8}", page) for w in re.findall(r"(?:origWhen|when)=(\d{4}-\d\d-\d\d \d\d:\d\d:\d\d)", block) if w > now})
    print("now", now, "; next alerts due:", due[:4], flush=True)
    if not due:
        wrong.append("no time was found for the next alert")
        return
    shell("dumpsys notification --noredact > /dev/null", check=False)
    at = time.strptime(due[0], "%Y-%m-%d %H:%M:%S")
    before = time.localtime(time.mktime(at) - 25)
    shell("date " + time.strftime("%m%d%H%M%Y.%S", before))
    time.sleep(70)
    told = re.findall(r"NotificationRecord\([^\n]*pkg=" + re.escape(APP) + r"[^\n]*", shell("dumpsys notification --noredact"))
    top = shell("dumpsys activity activities | grep -m1 topResumedActivity", check=False).strip()
    print("after", due[0], ": notifications", len(told), ";", top[:160], flush=True)
    shot("update-2-alert")
    if not told and "Alarm" not in top:
        wrong.append(f"the alert due at {due[0]} did not come")


def exact():
    """What a person allows under 'Alarms and reminders'. Without it Android may hold an alert back by ten minutes."""
    shell(f"appops set {APP} SCHEDULE_EXACT_ALARM allow")
    time.sleep(3)


def keep(settings):
    """Puts settings into the app's own file, as if they had been chosen in it."""
    shell(f"am force-stop {APP}")
    text = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <string name=\"settings_v1\">" + html.escape(json.dumps(settings)) + "</string>\n</map>\n"
    open(f"{OUT}/kept.xml", "w").write(text)
    adb("push", f"{OUT}/kept.xml", "/data/local/tmp/kept.xml")
    shell(f"cat /data/local/tmp/kept.xml > /data/data/{APP}/shared_prefs/jantri.xml")


def ringing():
    return "Test alarm" in shell(f"dumpsys notification --noredact | grep -A60 'pkg={APP}'", check=False)


def finger(left, right, y):
    """A finger that touches, moves in steps and lifts. `input swipe` can lift without ever moving when the phone is
    slow over the touch, which no finger does, so an alarm would seem not to stop."""
    steps = [left + (right - left) * i // 8 for i in range(1, 9)]
    shell("; ".join([f"input motionevent DOWN {left} {y}"] + [f"input motionevent MOVE {x} {y}" for x in steps] + [f"input motionevent UP {right} {y}"]))


def slide(name, seen, receiver):
    """Slides the alarm to a stop, once."""
    if "Stop" not in seen:
        return
    left, top, right, low = seen["Stop"]
    before = ringing()
    finger(left + 90, right - 20, (top + low) // 2)
    time.sleep(2)
    after = ringing()
    print(f"{name}: {'ringing' if before else 'silent'} before the slide, {'ringing' if after else 'silent'} after it")
    if not before:
        wrong.append(f"{name}: the alarm was not ringing")
    if after:
        shot(f"alarm-{name}-after-sliding")
        wrong.append(f"{name}: sliding did not stop the alarm")
        shell(f"am broadcast -n {receiver} -a com.anaskhan.jantri.STOP --es kind test > /dev/null")
    time.sleep(3)


def alarms():
    """In every design, light and dark, the app opens and an alarm takes over the locked phone and can be stopped."""
    adb("install", "-r", "-g", APK)
    exact()
    launch()
    shell("input keyevent 4")
    opened("first opening")
    mine = saved() or {}
    if not mine:
        tab(3)
        press("Switch to light theme")
        mine = saved()
    receiver = f"{APP}/com.anaskhan.jantri.notify.AlarmReceiver"
    for design in TITLES:
        for look in ("DARK", "LIGHT"):
            name = f"{design}-{look.lower()}"
            mine.update(design=design.upper(), look=look, ringAsAlarm=True)
            keep(mine)
            launch()
            opened(name)
            shot(f"alarm-{name}-today")
            shell("input keyevent 223")
            time.sleep(3)
            shell(f"am broadcast -n {receiver} --es kind test > /dev/null")
            for _ in range(12):
                seen = dict(words())
                if "Stop" in seen and "Snooze 5 minutes" in seen:
                    break
                time.sleep(2)
            else:
                wrong.append(f"{name}: the alarm did not open over the locked phone: {list(seen)[:8]}; {shell('dumpsys activity activities | grep -m1 topResumedActivity', check=False).strip()[:140]}")
            shot(f"alarm-{name}")
            edges(f"{name} alarm")
            alive(f"{name}, its alarm")
            slide(name, seen, receiver)
            shell("input keyevent 224; wm dismiss-keyguard")
            time.sleep(2)


def update(old):
    """Someone with the older app, their own place, changed times and alerts, gets this one over it."""
    adb("uninstall", APP, check=False)
    adb("install", "-r", "-g", old)
    exact()
    launch()
    shell("input keyevent 4")
    time.sleep(3)
    print("older app:", shell(f"dumpsys package {APP} | grep versionName").strip(), flush=True)
    mine = saved()
    if not mine:
        raise SystemExit("The older app saved nothing")
    mine.update(placeName="Panjim, Goa", lat=15.4989, lng=73.8278, asr="HANAFI", adjFajr=3, adjIsha=-4, sehriSafetyMin=5, iftarSafetyMin=2,
                prayerAlerts=["FAJR", "ASR", "ISHA"], notifySehriEndEnabled=True, notifyIftarEnabled=True, notifyOutsideRamadan=True, use24Hour=True,
                ringAsAlarm=True, sunMarginMin=20, monthShifts={"1448-9": 1}, placeAsked=True, placeIsGuess=False)
    keep(mine)
    launch()
    # The older app reads this and writes it out again in its own way. Its switch for light and dark stands on Duas, not on Today.
    find_bar()
    tab(3)
    press("Switch to light theme")
    shot("update-0-older")
    before = saved()
    if before.get("placeName") != "Panjim, Goa" or before.get("look") != "LIGHT":
        raise SystemExit(f"The older app did not take the settings: {before}")
    adb("install", "-r", "-g", APK)
    print("this app:", shell(f"dumpsys package {APP} | grep versionName").strip(), flush=True)
    time.sleep(5)
    named = len(re.findall(APP, shell("dumpsys alarm")))
    print("alarms named after the update, before it is opened:", named, flush=True)
    launch()
    opened("after the update")
    shot("update-1-this")
    alive("after the update")
    seen = [n for n, _ in words()]
    for want in ("Panjim", "Alert for Asr, on", "Alert for Isha, on", "Alert for Dhuhr, off", "Alert for Sehri ends, on"):
        if not any(n.startswith(want) for n in seen):
            wrong.append(f"after the update '{want}' is not on Today: {seen[:30]}")
    # The app writes its settings out when one changes; the switch for light and dark stands on every page.
    find_bar()
    tab(3)
    press("Switch to dark theme")
    after = saved()
    lost = {k: (v, after.get(k)) for k, v in before.items() if k not in ("look", "design") and after.get(k) != v}
    want = before.get("design") if (before.get("design") or "").lower() in TITLES else "TASBIH" if before.get("design") == "BAGH" else "ZAMEEN"
    print("design:", before.get("design"), "became", after.get("design"), flush=True)
    if after.get("design") != want:
        wrong.append(f"the design became {after.get('design')}, not {want}")
    if "quiet" in after and after["quiet"]:
        wrong.append(f"sounds were switched off by the update: {after['quiet']}")
    print("settings kept:", len(before) - len(lost), "of", len(before), "; new:", sorted(set(after) - set(before)), flush=True)
    if lost:
        wrong.append(f"lost in the update: {lost}")
    if not named:
        wrong.append("no alert is set after the update")
    rings()


def done():
    frames = shell(f"dumpsys gfxinfo {APP}", check=False)[:6000]
    open(f"{OUT}/frames.txt", "w").write(frames)
    print("\n".join(l for l in frames.splitlines() if re.search("Total frames|Janky|percentile|TOTAL", l)))
    print(shell(f"dumpsys meminfo {APP} | grep -E 'TOTAL|Graphics|Native Heap'", check=False))
    open(f"{OUT}/wrong.txt", "w").write("\n".join(wrong) or "Nothing wrong.")
    print("\n".join(wrong) or "Nothing wrong.")
    sys.exit(1 if wrong else 0)


def colours(name):
    """The mean colour of three columns, every 40 down, so that the phone's page can be held against the drawing."""
    from PIL import Image
    page = Image.open(f"{OUT}/{name}.png").convert("RGB").resize((3, H // 40), Image.BOX)
    rows = ["".join("%02x%02x%02x" % page.getpixel((x, y)) for x in range(3)) for y in range(page.height)]
    print(f"   colours {name}:", " ".join(rows), flush=True)


def tour():
    for n in range(5):
        tab(n, 2.4)
    # Filming makes this phone slower still, and a tap can get lost.
    for _ in range(4):
        seen = [n for n, _ in words()]
        if any(n.startswith("Dhuhr") for n in seen):
            break
        if "Back" in seen:
            press("Back")
        tab(0, 4)
        top()
    if press("Dhuhr", 4):
        press("Back")
    time.sleep(2)


def light(design):
    # One switch in the same spot on every page.
    spots = {}
    for n, page in enumerate(("today", "ramadan", "moon", "duas", "settings")):
        tab(n, 3)
        top()
        spots[page] = next((b for w, b in words() if w.startswith("Switch to light theme")), None)
    print("   the switch stands at", spots, flush=True)
    middles = [((b[0] + b[2]) // 2, (b[1] + b[3]) // 2) for b in spots.values() if b]
    if len(middles) < 5 or max(max(m) - min(m) for m in zip(*middles)) > 6:
        wrong.append(f"{design}: the switch is not in one spot on every page: {spots}")
    press("Switch to light theme")
    pages(design, "light")


BAR = 0.94


def play(design):
    """Moves the picture on Today by hand; every time and every alert must be the same after it."""
    tab(0, 4)
    top()
    def fixed():
        return sorted(n for n, _ in words() if re.fullmatch(r"\d{1,2}:\d\d", n) or n.startswith("Alert for"))
    # The countdown runs on by itself, so it is left out: only what stays the same untouched is held against what is there after.
    first = fixed()
    time.sleep(3)
    still = [n for n in fixed() if n in first]

    def move():
        swipe(0.45, 0.6, 0.2, 0.58, 500, 0.6)
        swipe(0.7, 0.5, 0.4, 0.42, 700, 0.6)
        swipe(0.16, 0.45, 0.16, 0.36, 500, 3)
        for thing in ("The ball", "The weight of Isha"):
            spot = next((b for n, b in words() if n.startswith(thing)), None)
            if spot:
                shell(f"input tap {(spot[0] + spot[2]) // 2} {(spot[1] + spot[3]) // 2}")
        time.sleep(6)

    film(f"film-play-{design}", move)
    alive(f"{design}, moved by hand")
    after = fixed()
    if len(still) < 14 or [n for n in after if n in still] != still or len(after) > len(first):
        wrong.append(f"{design}: moving the picture changed what is written: {still} became {after}")


def find_bar():
    global BAR
    BAR = next(((b[1] + b[3]) / 2 / H for n, b in words() if n == "Settings"), 0.94)


print("Android", shell("getprop ro.build.version.release").strip(), flush=True)


# ---- the new Print page, for this branch only ----
def show(name, picture=None, wide=540):
    """Puts a picture into the log, small, since this is where it can be read from."""
    import base64, io
    from PIL import Image
    im = Image.open(picture or f"{OUT}/{name}.png").convert("RGB")
    im = im.resize((wide, im.height * wide // im.width), Image.LANCZOS)
    b = io.BytesIO(); im.save(b, "JPEG", quality=82, optimize=True)
    text = base64.b64encode(b.getvalue()).decode()
    for i in range(0, len(text), 4000):
        print(f"PIC {name} {i // 4000:04d} {text[i:i + 4000]}", flush=True)


def page_is(text, most=40):
    """Waits until the sheet on the wall is the one that was asked for."""
    for _ in range(most):
        if any(w.startswith("The printed page, " + text) for w, _ in words()):
            return True
        time.sleep(1)
    wrong.append(f"the sheet on the wall is not {text}: {[w for w, _ in words()][:14]}")
    return False


def begin(design, look):
    mine = saved() or {"placeName": "Bhopal, Madhya Pradesh", "placeAsked": True}
    mine.update(design=design.upper(), look=look, placeAsked=True)
    keep(mine)
    shell(f"cmd uimode night {'yes' if look == 'DARK' else 'no'}")
    launch()
    find_bar()
    # On a low screen the page has to be scrolled to.
    press("Settings", 4)
    for _ in range(5):
        if any(w.startswith("Print a jantri") for w, _ in words()):
            break
        swipe(0.5, 0.72, 0.5, 0.4, 500, 2.5)
    press("Print a jantri", 5)
    page_is("Ramadan 1448")
    time.sleep(5)


def printed(name, button, most, frames=10):
    """Presses Print, films it, and waits for the file."""
    had = set(shell("ls /sdcard/Download/", check=False).splitlines())
    shell(f"screenrecord --bit-rate 12000000 --time-limit {min(170, most)} /sdcard/{name}.mp4 > /dev/null 2>&1 &")
    time.sleep(1.5)
    press(button, 0.3)
    began = time.time(); seen = []
    while time.time() - began < most:
        seen = [w for w, _ in words()]
        if "Printed" in seen or "Not printed" in seen:
            break
        time.sleep(0.5)
    took = time.time() - began
    shell("pkill -2 screenrecord", check=False)
    time.sleep(3)
    new = [f for f in shell("ls /sdcard/Download/", check=False).splitlines() if f not in had]
    print(f"{name}: {new} after {took:.0f} s, {seen[:8]}", flush=True)
    if "Printed" not in seen or len(new) != 1:
        wrong.append(f"{name}: no PDF came out: {seen[:12]}, {new}")
    adb("pull", f"/sdcard/{name}.mp4", f"{OUT}/{name}.mp4", check=False)
    if os.path.exists(f"{OUT}/{name}.mp4"):
        long = float(subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", f"{OUT}/{name}.mp4"], capture_output=True, text=True).stdout or 1)
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", f"{OUT}/{name}.mp4", "-vf", f"fps={frames}/{long:.2f},scale=270:-1,tile=5x{-(-frames // 5)}", "-frames:v", "1", f"{OUT}/{name}-film.png"])
        if os.path.exists(f"{OUT}/{name}-film.png"):
            show(f"{name}-film", wide=1350)
    for f in new:
        adb("pull", f"/sdcard/Download/{f}", f"{OUT}/{name}.pdf")
        print(subprocess.run(["pdfinfo", f"{OUT}/{name}.pdf"], capture_output=True, text=True).stdout.replace("\n", "; "), flush=True)
        subprocess.run(["pdftoppm", "-r", "40", "-png", "-l", "1", f"{OUT}/{name}.pdf", f"{OUT}/{name}-page"])
    alive(name)


def seen_page(name):
    shot(name); show(name); edges(name); alive(name)


def wall(design):
    begin(design, "DARK")
    seen_page(f"{design}-dark")
    for what, then in (("Style", "Naam"), ("Paper", "A4"), ("Extra edge", "Extra edge for a print shop")):
        press(what, 2)
        press(then, 5)
        seen_page(f"{design}-dark-{what.split()[0].lower()}")
        press("Back to the choices", 2)
    press("Paper", 2); press("Wall", 3); press("Back to the choices", 2)
    press("One month", 5)
    seen_page(f"{design}-dark-month")
    press("Next month", 5)
    print("   next month:", [w for w, _ in words() if w.startswith("The printed page")], flush=True)
    press("Ramadan", 4)
    page_is("Ramadan 1448")
    swipe(0.7, 0.35, 0.2, 0.35, 300, 5)
    page_is("Ramadan 1449")
    swipe(0.25, 0.35, 0.8, 0.35, 300, 5)
    page_is("Ramadan 1448")
    shell(f"dumpsys gfxinfo {APP} reset > /dev/null", check=False)
    printed(f"{design}-dark-print", "Print as a PDF", 120)
    print("frames while printing:", "; ".join(l.strip() for l in shell(f"dumpsys gfxinfo {APP}", check=False).splitlines() if re.search("Total frames|Janky|th percentile", l)), flush=True)
    time.sleep(2)
    seen_page(f"{design}-dark-printed")
    press("Share", 6)
    top_now = shell("dumpsys activity activities | grep -m1 topResumedActivity", check=False)
    if "hooser" not in top_now and "esolver" not in top_now:
        wrong.append(f"Share did not open the phone's list: {top_now.strip()[:160]}")
    shell("input keyevent 4"); time.sleep(3)
    press("Print another", 3)
    if design in ("tasbih", "zeena"):
        press("Whole year", 5)
        printed(f"{design}-dark-year", "Print all twelve as a PDF", 165, 15)
        press("Print another", 3)
    begin(design, "LIGHT")
    seen_page(f"{design}-light")
    # Stopped half way, nothing is left behind.
    had = shell("ls /sdcard/Download/ | wc -l", check=False).strip()
    press("Whole year", 4); press("Print all twelve as a PDF", 2.5); shot(f"{design}-light-printing")
    now = [w for w, _ in words()]
    if "Stop" in now: press("Stop", 6)
    else: wrong.append(f"{design}: no Stop while printing: {now[:12]}")
    show(f"{design}-light-printing")
    if shell("ls /sdcard/Download/ | wc -l", check=False).strip() != had:
        wrong.append(f"{design}: a stopped printing left a file")
    global W, H
    shell("wm size 720x1280; wm density 320; settings put system font_scale 1.3"); W, H = 720, 1280
    begin(design, "LIGHT")
    seen_page(f"{design}-small-large-letters")
    press("Style", 3)
    seen_page(f"{design}-small-style")
    shell("settings put system font_scale 1.0")
    begin(design, "DARK")
    seen_page(f"{design}-small")
    shell("wm size reset; wm density reset; settings put system accelerometer_rotation 0; settings put system user_rotation 1")
    time.sleep(6)
    shot(f"{design}-side"); show(f"{design}-side", wide=900); alive("on its side")
    shell("settings put system user_rotation 0")
    shell("settings put global animator_duration_scale 0")
    begin(design, "DARK")
    printed(f"{design}-still-print", "Print as a PDF", 90, 5)


def rest(design):
    """What is left of the page: printing that is stopped, a low screen in the dark, and a phone with animations off."""
    global W, H
    shell("settings put system accelerometer_rotation 0")
    begin(design, "DARK"); shell("settings put system user_rotation 1")
    time.sleep(6); shot(f"{design}-side"); show(f"{design}-side", wide=900); alive("on its side")
    shell("settings put system user_rotation 3"); time.sleep(6); shot(f"{design}-side-other"); show(f"{design}-side-other", wide=900)
    press("Today", 4); shot(f"{design}-side-today"); show(f"{design}-side-today", wide=900); alive("today on its side")
    shell("settings put system user_rotation 0"); time.sleep(3)
    shell("settings put global animator_duration_scale 0")
    begin(design, "DARK")
    printed(f"{design}-still-print", "Print as a PDF", 90, 5)


def first(olds):
    """What a new phone opens in, and what an older app's owner keeps."""
    def design():
        page = shell(f"cat /data/data/{APP}/shared_prefs/jantri.xml", check=False)
        return saved().get("design"), (re.findall(r'name="first_design">(\w+)<', page) or [None])[0]

    def looks(name, want, asks=True):
        # The question of where the phone is comes only once. Back would otherwise leave the app.
        launch()
        if asks: shell("input keyevent 4")
        time.sleep(2); front(name); opened(name); shot(f"first-{name}"); show(f"first-{name}", wide=360)
        got = design()
        print(f"{name}: {got}, wanted {want}", flush=True)
        if (got[0] or got[1]) != want or (got[1] and got[0] and got[0] != want):
            wrong.append(f"{name}: {got}, not {want}")

    adb("uninstall", APP, check=False); adb("install", "-r", "-g", APK)
    shell("monkey -p x 0", check=False)
    shell(f"am start -n {APP}/com.anaskhan.jantri.MainActivity"); time.sleep(0.4); shot("first-start"); show("first-start", wide=360)
    looks("new-phone", "TASBIH")
    adb("install", "-r", "-g", APK); looks("new-phone-updated-later", "TASBIH", False)
    for old in olds:
        which = old.split("/")[-1].removesuffix(".apk")
        adb("uninstall", APP, check=False); adb("install", "-r", "-g", old); launch(); time.sleep(4); shell(f"am force-stop {APP}"); shell(f"rm -f /data/data/{APP}/shared_prefs/jantri.xml")
        adb("install", "-r", "-g", APK); looks(f"{which}-never-chose", "ZAMEEN")
        for had in ("ZAMEEN", "SAAYA"):
            adb("uninstall", APP, check=False); adb("install", "-r", "-g", old); launch(); shell("input keyevent 4"); time.sleep(3); shell(f"am force-stop {APP}")
            mine = saved() or {"placeName": "Bhopal, Madhya Pradesh"}; mine.update(design=had, placeAsked=True, look="LIGHT"); keep(mine); launch(); time.sleep(3)
            adb("install", "-r", "-g", APK); looks(f"{which}-had-{had.lower()}", had, False)


if PART.startswith(("wall-", "rest-")):
    adb("uninstall", APP, check=False)
    adb("install", "-r", "-g", APK)
    launch(); shell("input keyevent 4"); time.sleep(3); opened("first opening"); find_bar()
    (wall if PART.startswith("wall-") else rest)(PART[5:])
    done()
if PART == "first":
    first(sys.argv[4:])
    done()

print("Android", shell("getprop ro.build.version.release").strip(), flush=True)
if PART == "alarms":
    alarms()
    done()
if PART == "update":
    update(sys.argv[4])
    done()
if PART == "update-testers":
    update(sys.argv[5])
    done()
if PART == "clear":
    adb("uninstall", APP, check=False)
    adb("install", "-r", "-g", APK)
    launch(); shell("input keyevent 4"); time.sleep(3); opened("first opening")
    mine = saved() or {}
    for look in ("DARK", "LIGHT"):
        mine.update(placeName="Panjim, Goa", lat=15.4989, lng=73.8278, adjDhuhr=32, design="TASBIH", look=look, placeAsked=True, placeIsGuess=False)
        for when in ("010207282027.26", "010212332027.00", "010212502027.00", "010218052027.00", "010220102027.00", "010200102027.00", "022017402027.00"):
            keep(mine); shell(f"date {when}"); launch(); opened(f"{look} {when}"); time.sleep(5)
            name = f"clear-{look.lower()}-{when[:8]}"
            shot(name); show(name); edges(name); alive(name)
            seen = words(); mark = next((b for w, b in seen if w.startswith("Now ")), None)
            print(name, [w for w, _ in seen][:60], flush=True)
            if not mark: wrong.append(f"{name}: nothing marks now")
            if any("bead" in w for w, _ in seen): wrong.append(f"{name}: still speaks of a bead")
            for w, b in seen:
                if mark and not w.startswith("Now ") and b[1] < mark[3] - 4 and b[3] > mark[1] + 4 and b[3] - b[1] < 0.1 * H: print("   beside the mark:", w, b, mark, flush=True)
    keep(mine); shell("date 010216382027.40"); launch(); opened("before Asr")
    film("film-asr", lambda: time.sleep(45)); shot("clear-after-asr"); show("clear-after-asr")
    done()

adb("uninstall", APP, check=False)
adb("install", "-r", "-g", APK)
launch()
print(shell("wm density"))
shot("0-first-open")
shell("input keyevent 4")
time.sleep(2)
opened("first opening")
shell(f"am force-stop {APP}")
launch()
opened("second opening")
find_bar()

def find(text, tries=14):
    """Brings a word on the print page into the middle of the screen, scrolling down and then up."""
    for n in range(tries):
        spot = next((b for w, b in words() if w == text), None)
        if spot and 0.05 * H < (spot[1] + spot[3]) / 2 < 0.8 * H:
            return spot
        down = n < tries // 2
        swipe(0.5, 0.7 if down else 0.35, 0.5, 0.35 if down else 0.7, 600, 1.5)
    wrong.append(f"print page: '{text}' was not found: {[w for w, _ in words()][:20]}")
    return None


def pick(text, wait=2):
    spot = find(text)
    if spot:
        shell(f"input tap {(spot[0] + spot[2]) // 2} {(spot[1] + spot[3]) // 2}")
        time.sleep(wait)
    return spot


def save(name, button="Save as a PDF", most=150):
    """Saves a PDF from the app, takes it off the phone and says how long it took."""
    had = set(shell("ls /sdcard/Download/").splitlines())
    if not pick(button, 0.5):
        return
    began = time.time()
    while time.time() - began < most:
        seen = [w for w, _ in words()]
        # The line about the file before may still stand there when this slow phone has not drawn the press yet.
        new = [f for f in shell("ls /sdcard/Download/").splitlines() if f not in had]
        if new and "Saved in Downloads" in seen and not any(w.startswith("Making the PDF") for w in seen):
            break
        if any("could not be saved" in w for w in seen):
            wrong.append(f"{name}: the app says the PDF could not be saved")
            print(shell("logcat -d | grep -i -E 'sqlite|mediaprovider|OutOfMemory|jantri' | tail -n 25", check=False), flush=True)
            return
        time.sleep(1)
    else:
        wrong.append(f"{name}: no PDF after {most} s: {seen[:20]}")
        return
    took = time.time() - began
    files = [f for f in shell("ls /sdcard/Download/").splitlines() if f not in had]
    print(f"{name}: {files} in {took:.0f} s;", shell(f"dumpsys meminfo {APP} | grep -E 'TOTAL PSS'", check=False).strip(), flush=True)
    if len(files) != 1:
        wrong.append(f"{name}: files in Downloads: {files}")
    for f in files:
        adb("pull", f"/sdcard/Download/{f}", f"{OUT}/{name}.pdf")
        # What the file holds, in few enough colours to be held against the same page made on a computer.
        from PIL import Image
        print(subprocess.run(["pdfinfo", f"{OUT}/{name}.pdf"], capture_output=True, text=True).stdout.replace("\n", "; "), flush=True)
        subprocess.run(["pdftoppm", "-r", "20", "-png", f"{OUT}/{name}.pdf", f"{OUT}/{name}-page"], check=True)
        for page in sorted(f for f in os.listdir(OUT) if f.startswith(f"{name}-page")):
            small = Image.open(f"{OUT}/{page}").convert("RGB").resize((16, 24), Image.BOX)
            print(f"GRID {page}", "".join("%02x%02x%02x" % small.getpixel((x, y)) for y in range(24) for x in range(16)), flush=True)
    alive(name)


def printing():
    settings_page("Print a jantri")
    time.sleep(6)
    shot("print-first")
    for style in ("Tasbih", "Zeena", "Zameen", "Khajoor", "Naam"):
        pick(style, 1)
        edges(f"print page, {style}")
        top()
        for _ in range(20):
            if any(w == "The printed page" for w, _ in words()):
                break
            time.sleep(1.5)
        else:
            wrong.append(f"{style}: the preview did not come")
        shot(f"print-{style.lower()}")
        alive(f"preview of {style}")
        save(f"{style.lower()}-ramadan-wall")
    shot("print-saved")
    # The saved file can be opened and shared.
    if pick("Share", 6):
        front_now = shell("dumpsys activity activities | grep -m1 topResumedActivity", check=False).strip()
        print("share:", front_now[:160], flush=True)
        shot("print-share")
        if "hooser" not in front_now and "esolver" not in front_now:
            wrong.append(f"Share did not open the phone's list: {front_now[:160]}")
        shell("input keyevent 4")
        time.sleep(3)
    front("after sharing")
    if not any(w == "Share" for w, _ in words()):
        settings_page("Print a jantri")
        time.sleep(3)
    pick("A4, 21 × 29.7 cm") if any(w.startswith("A4, 21") for w, _ in words()) else None
    top()
    pick("One month", 3)
    pick("English months", 3)
    shot("print-month")
    pick("Zeena", 4)
    save("zeena-month")
    top()
    pick("Whole year", 3)
    pick("Mixed", 4)
    shot("print-mixed")
    save("year-mixed", "Save all twelve months as a PDF", 600)
    shot("print-year-saved")
    # The same page in the light look.
    top()
    press("Back")
    tab(3)
    press("Switch to light theme")
    settings_page("Print a jantri")
    time.sleep(6)
    shot("print-light")
    find("Mixed") if any(w == "Mixed" for w, _ in words()) else find("Naam")
    shot("print-light-styles")


if PART == "print":
    printing()
elif PART == "zameen":
    pages("zameen", "dark")
    duas("zameen")
    film("film-zameen", tour)
    play("zameen")
    tab(0)
    top()
    page_of("Asr")
    shot("zameen-asr")
    press("Back")
    light("zameen")

    # Past midnight, a small screen with large letters, and a phone on its side.
    shell("date 123100302026.00")
    launch()
    shot("zameen-past-midnight")
    shell("date 123016522026.00")
    shell("wm size 720x1280; wm density 320; settings put system font_scale 1.3")
    W, H = 720, 1280
    launch()
    shot("small-zameen")
    edges("small screen, large letters")
    shell("wm size reset; wm density reset; settings put system font_scale 1.0")
    W, H = map(int, re.findall(r"(\d+)x(\d+)", shell("wm size"))[-1])
    shell("settings put system accelerometer_rotation 0; settings put system user_rotation 1")
    time.sleep(4)
    shot("side-zameen")
    alive("on its side")
elif PART in ("zeena", "saaya", "saahul"):
    settings_page("Design")
    choose(PART)
    alive("the switch")
    if saved().get("design") != PART.upper():
        wrong.append(f"the switch did not change the design: {saved().get('design')}")
    # The later designs stand further down, and the way back is at the top of the page.
    top()
    press("Back")
    pages(PART, "dark")
    play(PART)
    tab(0)
    page_of("Asr")
    shot(f"{PART}-asr")
    press("Back")
    light(PART)
    shell("wm size 720x1280; wm density 320; settings put system font_scale 1.3")
    W, H = 720, 1280
    launch()
    shot(f"small-{PART}")
    edges("small screen, large letters")
else:
    def switch():
        settings_page("Design")
        time.sleep(1)
        choose("tasbih")
        shot("switch-design-tasbih")
        tab(0, 4)
        tab(1, 3)
        tab(2, 3)

    film("film-switch", switch)
    alive("the switch")
    settings_page("Design")
    if saved().get("design") != "TASBIH":
        wrong.append("the switch did not change the design")
    press("Back")
    pages("tasbih", "dark")
    duas("tasbih")
    film("film-tasbih", tour)
    play("tasbih")
    shell("date 123017432026.40")
    launch()
    film("film-maghrib", lambda: time.sleep(40))
    shot("tasbih-after-maghrib")
    shell("date 123016522026.00")
    settings_page("Print a jantri")
    time.sleep(4)
    shot("tasbih-print")
    swipe(0.75, 0.35, 0.2, 0.35, 300, 4)
    if not any("1449" in n for n, _ in words()):
        wrong.append(f"a swipe did not turn the printed page: {[n for n, _ in words()][:12]}")
    shot("tasbih-print-next")
    shell("input keyevent 4")
    time.sleep(1)
    light("tasbih")

done()
