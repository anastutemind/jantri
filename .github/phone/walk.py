"""Walks through the trial app on a virtual phone with real taps and swipes, and keeps pictures and films of it.

    walk.py APK FOLDER DESIGN            zameen, tasbih, zeena, saaya or saahul: every page, dark and light
    walk.py APK FOLDER update OLD_APK    puts the app over an older one and looks for lost settings

It stops with an error if the app closes itself, if a page can be dragged sideways, or if a swipe leaves a page part way.
"""
import html
import json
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
    """Drags the page down until nothing on it moves any more. The finger always moves, however slow the phone is over the touch."""
    x, low, high = W // 2, int(0.45 * H), int(0.88 * H)
    last = None
    for _ in range(10):
        steps = "; ".join(f"input motionevent MOVE {x} {low + (high - low) * i // 4}" for i in range(1, 5))
        shell(f"input motionevent DOWN {x} {low}; {steps}; input motionevent UP {x} {high}")
        time.sleep(0.8)
        # Times run on by themselves, so they are left out.
        now = [(n, b[1]) for n, b in words() if not re.search(r"\d:\d\d|\bin \d", n)]
        if now == last:
            return
        last = now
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
    shell(f"am start -W -n {APP}/com.anaskhan.jantri.MainActivity")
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
                ringAsAlarm=True, design="SAAHUL", quiet=["BALL"], sunMarginMin=20, monthShifts={"1448-9": 1}, placeAsked=True, placeIsGuess=False)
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
    if "quiet" in after and after["quiet"] != before.get("quiet", []):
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
if PART == "alarms":
    alarms()
    done()
def asr(name):
    """Opens Asr's page and waits until its words are there. Asr is only tapped once it has stopped moving."""
    for _ in range(5):
        last = None
        for _ in range(12):
            seen = words()
            spot = dict(only(seen)).get("Asr")
            if spot and spot == last:
                break
            if any(n == "Back" for n, _ in seen):
                press("Back", 3)
            last = spot
            time.sleep(1)
        press("Asr", 2)
        for _ in range(12):
            if any(n.startswith("Alert me at Asr") for n, _ in words()):
                return True
            time.sleep(1)
    wrong.append(f"{name}: Asr's page did not open: {[n for n, _ in words()][:10]}")
    return False


def draws(name):
    """Measures Asr's page at work in three openings; then keeps a picture of it at rest."""
    for go in range(3):
        tab(0, 3)
        shell(f"dumpsys gfxinfo {APP} reset > /dev/null")
        began = time.time()
        there = asr(name)
        time.sleep(6)
        page = shell(f"dumpsys gfxinfo {APP}", check=False)
        found = {k: re.search(k + r": (\d+)", page) for k in ("Total frames rendered", "50th percentile", "90th percentile")}
        print(f"{name}, opening {go + 1}, {'open' if there else 'NOT OPEN'} after {time.time() - began - 6:.0f} s:", {k: int(v.group(1)) for k, v in found.items() if v}, flush=True)
        if go < 2:
            press("Back", 3)
    shell("date 123016522026.00")
    time.sleep(6)
    print(f"{name}:", [n for n, _ in words()][:14], flush=True)
    shot(name)
    press("Back", 2)


def speed(old):
    """Zameen's prayer page in the older app and in this one, on one phone: the same to look at, and quicker."""
    from PIL import Image, ImageChops, ImageStat
    adb("uninstall", APP, check=False)
    found = {}
    for which, apk in (("older", old), ("this", APK)):
        adb("install", "-r", "-g", apk)
        exact()
        launch()
        if which == "older":
            shell("input keyevent 4")
        opened(which)
        print(which, shell(f"dumpsys package {APP} | grep versionName").strip(), flush=True)
        for look in ("DARK", "LIGHT"):
            mine = saved()
            if not mine:
                tab(3); press("Switch to light theme"); mine = saved()
            mine.update(design="ZAMEEN", look=look, placeAsked=True)
            keep(mine)
            launch()
            opened(f"{which} {look}")
            find_bar()
            draws(f"{which}-{look.lower()}")
        alive(which)
    for look in ("dark", "light"):
        a, b = (Image.open(f"{OUT}/{w}-{look}.png").convert("RGB") for w in ("older", "this"))
        a, b = (p.crop((0, 90, p.width, p.height)) for p in (a, b))
        apart = ImageChops.difference(a, b).convert("L")
        far = sum(apart.histogram()[13:]) / (a.width * a.height)
        box = apart.point(lambda v: 255 if v > 12 else 0).getbbox()
        print(f"{look}: mean difference {ImageStat.Stat(apart).mean[0]:.2f} of 255, {far:.2%} of it by more than 12, within {box}", flush=True)
        if ImageStat.Stat(apart).mean[0] > 2 or far > 0.02:
            wrong.append(f"{look}: the page looks different from the older app's")


if PART == "speed":
    speed(sys.argv[4])
    done()
if PART == "update":
    update(sys.argv[4])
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

if PART == "zameen":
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
