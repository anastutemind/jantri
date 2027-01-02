"""Walks through the trial app on a virtual phone with real taps and swipes, and keeps pictures and films of it.

    walk.py APK FOLDER DESIGN            zameen, tasbih, zeena, saaya or saahul: every page, dark and light
    walk.py APK FOLDER update OLD_APK    puts the app over an older one and looks for lost settings

It stops with an error if the app closes itself, if a page can be dragged sideways, or if a swipe leaves a page part way.
"""
import html
import json
import math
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


def drag(x0, y0, x1, y1, wait=1.4):
    """A finger that touches, moves in steps and lifts. `input swipe` can lift without ever moving when the phone is slow
    over the touch, which no finger does, so a swipe would be taken for a tap."""
    spots = [(int((x0 + (x1 - x0) * i / 8) * W), int((y0 + (y1 - y0) * i / 8) * H)) for i in range(9)]
    shell("; ".join(f"input motionevent {'DOWN' if i == 0 else 'MOVE'} {x} {y}" for i, (x, y) in enumerate(spots)) + "; input motionevent UP %d %d" % spots[-1])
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
    for _ in range(5):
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
    # Zameen's Earth may be turned by hand and comes back by itself; a page that has slipped aside stays there.
    for _ in range(4):
        after = only(words())
        moved = [n for n, b in before.items() if n in after and abs(after[n][0] - b[0]) > 2]
        if not moved:
            return
        time.sleep(3)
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


def update(old):
    """Someone with the older app, their own place, changed times and alerts, gets this one over it."""
    adb("uninstall", APP, check=False)
    adb("install", "-r", "-g", old)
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
    shell(f"am force-stop {APP}")
    text = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <string name=\"settings_v1\">" + html.escape(json.dumps(mine)) + "</string>\n</map>\n"
    open(f"{OUT}/kept.xml", "w").write(text)
    adb("push", f"{OUT}/kept.xml", "/data/local/tmp/kept.xml")
    shell(f"cat /data/local/tmp/kept.xml > /data/data/{APP}/shared_prefs/jantri.xml")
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
    rings = len(re.findall(APP, shell("dumpsys alarm")))
    print("alarms named after the update, before it is opened:", rings, flush=True)
    launch()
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
    if not rings:
        wrong.append("no alert is set after the update")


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


def small(name):
    """A small copy of a picture, written into the log, for looking at the page where the files cannot be fetched."""
    import base64, io
    from PIL import Image
    kept = io.BytesIO()
    Image.open(f"{OUT}/{name}.png").convert("RGB").resize((360, H * 360 // W), Image.LANCZOS).save(kept, "JPEG", quality=70)
    text = base64.b64encode(kept.getvalue()).decode()
    for i in range(0, len(text), 900):
        print(f"PIC {name} {text[i:i + 900]}", flush=True)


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
        # On a slow phone a pull can fall short and leave the head of the page out of view.
        for _ in range(3):
            top()
            spots[page] = next((b for w, b in words() if w.startswith("Switch to light theme")), None)
            if spots[page]:
                break
    print("   the switch stands at", spots, flush=True)
    middles = [((b[0] + b[2]) // 2, (b[1] + b[3]) // 2) for b in spots.values() if b]
    if len(middles) < 5 or max(max(m) - min(m) for m in zip(*middles)) > 6:
        wrong.append(f"{design}: the switch is not in one spot on every page: {spots}")
    press("Switch to light theme")
    pages(design, "light")


BAR = 0.94


def says(*wanted, wait=12):
    """Waits until one of these words is on the screen, and tells which."""
    end = time.time() + wait
    while True:
        seen = [n for n, _ in words()]
        found = next((w for w in wanted if any(n.startswith(w) for n in seen)), None)
        if found or time.time() > end:
            return found or f"none of {wanted}, but {seen[:9]}"


def hold(way, strength=40.0):
    """Lays the phone flat with its top edge pointing [way] degrees from magnetic north, in the Earth's own field or in a stronger one."""
    a = math.radians(way)
    adb("emu", "sensor", "set", "acceleration", "0:0:9.81")
    adb("emu", "sensor", "set", "magnetic-field", f"{-math.sin(a) * strength * 0.95:.2f}:{math.cos(a) * strength * 0.95:.2f}:{-strength * 0.31:.2f}")


# From Panjim the qibla is 285.6 degrees from true north, and a compass there points about 1 degree west of that north.
PANJIM = 285.6 + 1.0


def qibla(design):
    """No place yet, then a town, then the compass: which way to turn, when it is faced, and when it cannot be trusted."""
    def want(what, *wanted):
        got = says(*wanted)
        print(f"   {design}, {what}: {got}", flush=True)
        if got not in wanted:
            wrong.append(f"{design}, {what}: {got}")
    # The swipes up to the top can land as a tap on a time while this phone is slow, which opens that time's page.
    for _ in range(3):
        tab(0, 3)
        top()
        if any(n == "Qibla" for n, _ in words()):
            break
    press("Qibla", 3)
    if saved().get("placeIsGuess", True):
        want("with no place", "Where are you?")
        shot(f"{design}-qibla-no-place")
        small(f"{design}-qibla-no-place")
        press("Set your place", 3)
        want("the way to the place page", "Find your town")
        press("Find your town", 3)
        press("Search a town")
        shell("input text Panaji")
        time.sleep(3)
        # The word typed stands above, the town itself under it.
        x0, y0, x1, y1 = [b for n, b in words() if n.startswith("Panaji")][-1]
        shell(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}")
        time.sleep(4)
        want("the new town", "Panaji")
        edges(f"{design} place")
        shot(f"{design}-place")
        small(f"{design}-place")
        press("Goa, 15", 3)
        want("the coordinates to change", "Coordinates")
        press("Cancel")
        press("Qibla from here", 3)
    for name, off, answer in (("38 to go", -38, "Turn right, a little more"), ("8 to go", -8, "Turn right, almost there"), ("faced", 0, "Facing the qibla"),
                              ("8 too far", 8, "Turn left, almost there"), ("far round", 95, "Turn left, a long way"), ("behind", 180, "Turn around")):
        hold(PANJIM + off)
        want(name, answer)
        edges(f"{design} qibla, {name}")
        shot(f"{design}-qibla-{name.replace(' ', '-')}")
        if off in (-38, 0):
            small(f"{design}-qibla-{name.replace(' ', '-')}")
    hold(PANJIM, 160.0)
    want("beside a magnet", "Not sure yet")
    shot(f"{design}-qibla-magnet")
    hold(PANJIM - 20)
    want("away from it again", "Turn right, almost there", "Turn right, a little more")
    alive(f"{design} qibla")
    # The same switch turns this page too.
    press("Switch to dark theme", 4)
    shot(f"{design}-qibla-dark")
    small(f"{design}-qibla-dark")
    edges(f"{design} qibla, dark")
    press("Back", 3)
    settings_page("Place")
    time.sleep(2)
    shot(f"{design}-place-dark")
    small(f"{design}-place-dark")
    # A town and two months whose names were once cut short.
    town("New Delhi")
    tab(0, 4)
    top()
    want("the town on Today", "New Delhi")
    shot(f"{design}-today-delhi")
    small(f"{design}-today-delhi")
    tab(2, 6)
    top()
    press("Dates", 4)
    swipe(0.5, 0.8, 0.5, 0.3, 700, 2)
    want("the longest month", "Jumada al-Awwal")
    shot(f"{design}-moon-dates")
    small(f"{design}-moon-dates")
    top()
    tab(4, 3)
    settings_page("Place")
    town("Panaji")
    press("Back")
    alive(f"{design} place")


def town(name):
    """Picks a town from the place page, which is open."""
    press("Find your town", 3)
    press("Search a town")
    shell(f"input text '{name.replace(' ', '%s')}'")
    time.sleep(3)
    x0, y0, x1, y1 = [b for n, b in words() if n.startswith(name)][-1]
    shell(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}")
    time.sleep(4)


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
        drag(0.45, 0.6, 0.2, 0.58, 0.6)
        drag(0.7, 0.5, 0.4, 0.42, 0.6)
        drag(0.16, 0.45, 0.16, 0.36, 3)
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
find_bar()

if PART == "zameen":
    # A new phone opens in the beads.
    settings_page("Design")
    choose("zameen")
    top()
    press("Back")
    pages("zameen", "dark")
    duas("zameen")
    film("film-zameen", tour)
    play("zameen")
    tab(0)
    top()
    press("Asr")
    shot("zameen-asr")
    press("Back")
    light("zameen")
    qibla("zameen")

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
    press("Asr")
    shot(f"{PART}-asr")
    press("Back")
    light(PART)
    qibla(PART)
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

    settings_page("Design")
    choose("zameen")
    top()
    press("Back")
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
    qibla("tasbih")

done()
